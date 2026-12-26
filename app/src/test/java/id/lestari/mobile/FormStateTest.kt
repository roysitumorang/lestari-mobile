package id.lestari.mobile

import id.lestari.mobile.ui.manage.FormState
import id.lestari.mobile.ui.manage.Kind
import id.lestari.mobile.ui.manage.Resources
import id.lestari.mobile.ui.manage.SettingsPages
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FormStateTest {
    private val fields = Resources.PRODUCTS.fields
    private val variants = fields.first { it.key == "variants" }

    private fun product() = JSONObject(
        """{"id": "p", "name": "Kaos", "item_type": "product", "selling_price": 50000, "purchase_price": 4333.33, "stock": 12, "price_type": "single", "track_stock": true, "wholesale_prices": [], "units": [], "ingredients": [], "variants": []}""",
    )

    @Test
    fun anEditSendsOnlyWhatChanged() {
        val form = FormState(fields, product())
        assertEquals("{}", form.toJson().toString())
        assertFalse(form.isChanged)
        assertEquals("4333.33", form.text("purchase_price"))
        form.set("stock", "24")
        assertTrue(form.isChanged)
        // with the stock it showed, so sales made meanwhile keep counting
        assertEquals("""{"stock":24,"stock_shown":12}""", form.toJson().toString())
        form.set("stock", "12")
        form.set("description", "Baru")
        assertEquals("""{"description":"Baru"}""", form.toJson().toString())
        form.set("name", " ")
        assertFalse(form.check("Wajib"))
        assertEquals(setOf("name"), form.errors.keys.toSet())
    }

    @Test
    fun variantsKeepTheirIdAndHideThePriceOfTheProduct() {
        val record = product().put("variants", org.json.JSONArray("""[{"id": "m", "name": "M", "selling_price": 50000, "stock": 5, "is_available": true}, {"id": "l", "name": "L", "selling_price": 55000, "stock": 8, "is_available": true}]"""))
        val form = FormState(fields, record)
        assertFalse(form.isVisible(fields.first { it.key == "selling_price" }))
        assertEquals("{}", form.toJson().toString())
        form.rowsOf("variants")[0].set("stock", "17")
        form.addRow(variants)
        form.rowsOf("variants")[2].set("name", "XL")
        form.rowsOf("variants")[2].set("selling_price", "60000")
        val sent = form.toJson().getJSONArray("variants")
        assertEquals("""{"stock":17,"stock_shown":5,"id":"m"}""", sent.getJSONObject(0).toString())
        assertEquals("""{"id":"l"}""", sent.getJSONObject(1).toString())
        assertEquals("""{"name":"XL","selling_price":60000,"is_available":true}""", sent.getJSONObject(2).toString())
        // without its variants the product has a price of its own again
        repeat(3) { form.removeRow(variants, form.rowsOf("variants")[0]) }
        assertEquals("[]", form.toJson().getJSONArray("variants").toString())
    }

    @Test
    fun aNewRecordNeedsItsPriceUnlessItHasVariants() {
        val form = FormState(fields)
        form.set("name", "Kopi")
        assertFalse(form.check("Wajib"))
        form.addRow(variants)
        assertTrue(form.check("Wajib"))
    }

    @Test
    fun settingsAreSentWhole() {
        val form = FormState(SettingsPages.ROUNDING.fields, JSONObject("""{"is_enabled": true, "mode": "up", "multiple": 500}"""))
        form.set("multiple", "1000")
        assertEquals("""{"is_enabled":true,"mode":"up","multiple":1000}""", form.toJson(isWhole = true).toString())
    }

    @Test
    fun numbersAsTheyAreTyped() {
        fun typed(vararg texts: String, kind: Kind = Kind.MONEY) = texts.fold("") { before, text -> FormState.cleanNumber(text, before, kind) }
        assertEquals("15000", typed("15.000"))
        assertEquals("15000", typed("1", "15", "15.", "15000"))
        assertEquals("4333.5", typed("4333", "4333,", "4333.5"))
        assertEquals("1.5", typed("1", "1.", "1.5", kind = Kind.NUMBER))
        assertEquals("1.5", typed("1", "1,", "1.5", kind = Kind.NUMBER))
        assertEquals("1.55", typed("1,", "1.5", "1.5,", "1.55", kind = Kind.NUMBER))
        assertEquals("0.5", typed("0", "0,", "0.5", kind = Kind.NUMBER))
        assertEquals("-7.257472", typed("-7.257472", kind = Kind.PLAIN_NUMBER))
        assertEquals("", typed("5", ""))
    }
}
