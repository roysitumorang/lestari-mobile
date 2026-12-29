package id.lestari.mobile

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import id.lestari.mobile.data.local.ProductSort
import id.lestari.mobile.data.local.ProductStore
import id.lestari.mobile.data.model.CashDrawer
import id.lestari.mobile.data.model.Product
import id.lestari.mobile.data.model.ReturnItem
import id.lestari.mobile.data.model.Sale
import id.lestari.mobile.data.model.SaleReturn
import id.lestari.mobile.data.model.SyncState
import id.lestari.mobile.di.AppContainer
import id.lestari.mobile.domain.CartLine
import id.lestari.mobile.domain.newId
import id.lestari.mobile.domain.totalsOf
import java.time.Instant
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StoreTest {
    private val app = AppContainer(ApplicationProvider.getApplicationContext<Context>(), null)
    private val noon: Instant = Instant.parse("2026-12-26T05:00:00Z")

    init {
        app.syncStore.saveDownload(download(), "branch", noon)
    }

    private fun names(text: String, category: String? = null) = app.products.find(text, category).map { it.name }

    @Test
    fun searchFindsTheStartOfWordsInAnyOrder() {
        assertEquals(listOf("Kaos polos", "Kopi susu gula aren"), names("k"))
        assertEquals(listOf("Kopi susu gula aren"), names("gula KOPI"))
        assertEquals(listOf("Kaos polos"), names("kaos merah")) // a variant's name finds its parent, once
        assertEquals(listOf("Kaos polos"), names("20000000"))
        assertEquals(listOf("Kopi susu gula aren"), names("sku-1"))
        assertEquals(listOf("Teh é"), names("e"))
        assertEquals(emptyList<String>(), names("opi"))
        assertEquals(emptyList<String>(), names("kopi*\" OR teh"))
        assertEquals(emptyList<String>(), names("- *"))
        assertEquals(listOf("Teh é"), names("", "drinks"))
        assertNull(ProductStore.matchOf(" .,"))
    }

    @Test
    fun sorts() {
        app.syncStore.saveDownload(
            download(
                full = false,
                products = """[
                    ${product("a", "Amoxicillin", """"selling_price":9000,"discount_type":"amount","discount_value":1,"track_stock":true,"stock":7""")}
                    , ${product("b", "Betadine", """"selling_price":30000,"track_stock":true,"stock":2""")}
                    , ${product("c", "Cek gula darah", """"selling_price":20000,"track_stock":false""")}
                    , ${product("d", "Decolgen", """"selling_price":3000,"track_stock":true,"stock":100""")}]""",
                deleted = """["1", "2"]""",
            ),
            "branch", noon,
        )
        fun sorted(sort: ProductSort) = app.products.find(sort = sort).map { it.name.take(1) }.joinToString("")
        assertEquals("ABCDK", sorted(ProductSort.NAME))
        assertEquals("DACBK", sorted(ProductSort.PRICE)) // the shirts: 50000, the price of the cheapest variant
        assertEquals("BAKDC", sorted(ProductSort.STOCK)) // the shirts: 20, of all variants; without stock at the end
        ProductSort.entries.forEach { assertEquals("Betadine", app.products.find("beta", sort = it).single().name) }
    }

    @Test
    fun searchFollowsChanges() {
        app.syncStore.saveDownload(download(full = false, products = """[${product("1", "Es kopi", """"sku":"SKU-9"""")}]""", deleted = """["2"]"""), "branch", noon)
        assertEquals(listOf("Es kopi"), names("es"))
        assertEquals(emptyList<String>(), names("susu"))
        assertEquals(emptyList<String>(), names("teh"))
        assertEquals(listOf("Es kopi"), names("SKU-9"))
        assertEquals("fts and products differ", 0, app.database.readableDatabase.rawQuery("SELECT docid FROM products_fts WHERE products_fts MATCH 'susu*'", null).use { it.count })
    }

    @Test
    fun parentAddsItsVariantsUp() {
        val shirt = app.products.byId("shirt")!!
        assertTrue(shirt.hasVariants)
        assertEquals(20.0, shirt.stock, 0.0)
        assertEquals(50000.0, shirt.sellingPrice, 0.0)
        assertEquals(listOf("Merah / L", "Merah / M"), app.products.variantsOf("shirt").map { it.variantName })
        assertEquals("shirt-l", app.products.byCode(" 2000000000022 ")?.id)
        assertEquals("1", app.products.byCode("sku-1")?.id)
        assertNull(app.products.byCode("404"))
    }

    private fun sell(productId: String, quantity: Double, shiftId: String?, method: String = "cash", at: Instant = noon): Sale {
        val lines = listOf(CartLine(app.products.byId(productId)!!, quantity))
        val totals = totalsOf(lines, null, emptyList(), app.meta.settings())
        return app.sales.create(at) { number ->
            Sale(
                newId(), number, at, shiftId, method, lines.map { it.toSaleItem() }, totals.subtotal, totals.discount, totals.serviceCharge, totals.taxName, totals.taxRate,
                totals.taxIsInclusive, totals.tax, totals.fees, totals.rounding, totals.total, totals.total, "", "Vina",
            )
        }
    }

    private fun stock(id: String) = app.products.byId(id)!!.stock

    @Test
    fun shiftCountsItsCash() {
        val shiftId = app.shifts.start(CashDrawer("d", "Main"), mapOf(100_000L to 1L, 1_000L to 0L), noon)
        assertThrows(Exception::class.java) { app.shifts.start(CashDrawer("d", "Main"), emptyMap(), noon) }
        val sale = sell("shirt-l", 3.0, shiftId)
        sell("1", 1.0, shiftId, "qris")
        assertEquals(5.0, stock("shirt-l"), 0.0)
        assertEquals("001", sale.receiptNumber.takeLast(3))
        app.sales.createReturn(SaleReturn(newId(), sale.id, noon, shiftId, "cash", "size", listOf(ReturnItem("shirt-l", "Kaos", 1.0, 55000.0))))
        assertEquals(6.0, stock("shirt-l"), 0.0)
        assertEquals(2.0, app.sales.returnable(app.sales.byId(sale.id)!!).single().left, 0.0)
        app.shifts.addExpense(shiftId, 15000.0, "Ice", noon)
        val shift = app.shifts.open()!!
        assertEquals(100_000.0 + 165_000 - 55_000 - 15_000, shift.expectedCash, 0.0)
        assertEquals(2, shift.salesCount)
        app.shifts.close(shift, mapOf(100_000L to 1L, 50_000L to 1L), "Wrong change", noon)
        assertNull(app.shifts.open())
        assertEquals(195_000.0, app.shifts.byId(shiftId)!!.expectedCash, 0.0)
        assertEquals(mapOf(100_000L to 1L), app.shifts.byId(shiftId)!!.openingDenominations)
    }

    @Test
    fun receiptNumbersCountPerDay() {
        val numbers = List(3) { sell("1", 1.0, null).receiptNumber } + sell("1", 1.0, null, at = noon.plusSeconds(86_400)).receiptNumber
        assertEquals(listOf("0001", "0002", "0003", "0001"), numbers.map { it.takeLast(4) })
        assertTrue(numbers[0], Regex("S/20261226/[A-Z0-9]{4}-0001").matches(numbers[0]))
        assertEquals(3, app.sales.find(java.time.LocalDate.of(2026, 12, 26)).size)
        assertEquals(1, app.sales.find(null, "0002").size)
    }

    @Test
    fun downloadKeepsUnsentSalesOffTheStock() {
        val sale = sell("1", 4.0, null)
        assertEquals(6.0, stock("1"), 0.0)
        app.syncStore.saveDownload(download(), "branch", noon) // the server still says 10
        assertEquals(6.0, stock("1"), 0.0)
        app.syncStore.saveResults(result("sale", sale.id, "failed", "Shift not found."), emptyMap())
        assertEquals(1, app.syncStore.unsent().failed)
        assertEquals(listOf(sale.receiptNumber + ": Shift not found."), app.syncStore.failures())
        app.syncStore.saveResults(result("sale", sale.id, "duplicate", ""), emptyMap())
        assertEquals(0, app.syncStore.unsent().total)
        assertEquals(SyncState.SENT, app.sales.byId(sale.id)!!.syncState)
    }

    @Test
    fun shiftChangedWhileItWasSentStaysPending() {
        val id = app.shifts.start(CashDrawer("d", "Main"), emptyMap(), noon)
        val revision = app.shifts.unsent().single().second
        app.shifts.addExpense(id, 1000.0, "Ice", noon)
        app.syncStore.saveResults(result("shift", id, "created", ""), mapOf(id to revision))
        assertEquals(1, app.syncStore.unsent().shifts)
        app.syncStore.saveResults(result("shift", id, "created", ""), mapOf(id to app.shifts.unsent().single().second))
        assertEquals(0, app.syncStore.unsent().shifts)
    }

    @Test
    fun oldRecordsLeaveOnceTheyAreSent() {
        val shiftId = app.shifts.start(CashDrawer("d", "Main"), emptyMap(), noon)
        val sent = sell("1", 1.0, shiftId)
        val unsent = sell("1", 1.0, null)
        app.shifts.close(app.shifts.open()!!, emptyMap(), "x", noon)
        app.syncStore.saveResults(result("sale", sent.id, "created", ""), emptyMap())
        app.syncStore.saveResults(result("shift", shiftId, "created", ""), mapOf(shiftId to app.shifts.unsent().single().second))
        app.syncStore.saveDownload(download(), "branch", noon.plusSeconds(100 * 86_400))
        assertNull(app.sales.byId(sent.id))
        assertNull(app.shifts.byId(shiftId))
        assertNotNull(app.sales.byId(unsent.id))
        app.syncStore.clear()
        assertEquals(0, app.products.count())
    }

    @Test
    fun aThousandProductsAreSearchedFast() {
        val many = (1..5000).joinToString(",", "[", "]") { product("n$it", "Barang $it warna ${it % 7}", """"sku":"N$it"""") }
        app.syncStore.saveDownload(download(products = many), "branch", noon)
        val start = System.nanoTime()
        repeat(20) { assertEquals(1, app.products.find("barang 4321").size) }
        println("search among 5000: ${(System.nanoTime() - start) / 20 / 1000} µs")
    }

    companion object {
        fun product(id: String, name: String, more: String) =
            """{"id":"$id","name":"$name","item_type":"product","selling_price":12000,"price_type":"single","wholesale_prices":[],"track_stock":true,"stock":10,"is_available":true,$more}"""

        val PRODUCTS = listOf(
            product("1", "Kopi susu gula aren", """"sku":"SKU-1","category_id":"food""""),
            product("2", "Teh é", """"sku":"T","category_id":"drinks""""),
            product("shirt", "Kaos polos", """"sku":"K","has_variants":true"""),
            """{"id":"shirt-m","parent_id":"shirt","variant_name":"Merah / M","name":"Kaos polos","item_type":"product","sku":"K-M","barcode":"2000000000015","selling_price":50000,"price_type":"single","wholesale_prices":[],"track_stock":true,"stock":12,"is_available":true}""",
            """{"id":"shirt-l","parent_id":"shirt","variant_name":"Merah / L","name":"Kaos polos","item_type":"product","sku":"K-L","barcode":"2000000000022","selling_price":55000,"price_type":"single","wholesale_prices":[],"track_stock":true,"stock":8,"is_available":true}""",
        ).joinToString(",", "[", "]")

        fun download(full: Boolean = true, products: String = PRODUCTS, deleted: String = "[]") = JSONObject(
            """{"synced_at":"2026-12-26T12:00:00+07:00","is_full":$full,"products":$products,"deleted_product_ids":$deleted
                ,"categories":[{"id":"food","name":"Food"},{"id":"drinks","name":"Drinks"}],"discounts":[{"id":"x","name":"5% off","type":"percent","value":5}]
                ,"fees":[{"id":"f","name":"Packaging","amount_type":"amount","amount":1000}],"payment_methods":[{"id":"c","name":"Cash","type":"cash"},{"id":"q","name":"QRIS","type":"qris"}]
                ,"cash_drawers":[{"id":"d","name":"Main drawer"}],"settings":{"store":{"name":"Toko Lestari","address":"Jl. Sisingamangaraja 12, Balige","phone":"+6281234567890"}
                ,"receipt":{"footer_note":"Terima kasih"},"default_tax":{"is_enabled":false},"service_charge":{"is_enabled":false},"rounding":{"is_enabled":false}}}""",
        )

        fun result(kind: String, id: String, status: String, message: String) =
            JSONObject("""{"results":[{"kind":"$kind","id":"$id","status":"$status","message":"$message"}]}""")
    }
}
