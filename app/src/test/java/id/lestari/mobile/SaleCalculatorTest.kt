package id.lestari.mobile

import id.lestari.mobile.data.model.Discount
import id.lestari.mobile.data.model.Fee
import id.lestari.mobile.data.model.Product
import id.lestari.mobile.data.model.Rounding
import id.lestari.mobile.data.model.ServiceCharge
import id.lestari.mobile.data.model.ShopSettings
import id.lestari.mobile.data.model.TaxRule
import id.lestari.mobile.data.model.WholesalePrice
import id.lestari.mobile.domain.CartLine
import id.lestari.mobile.domain.newId
import id.lestari.mobile.domain.parseNumber
import id.lestari.mobile.domain.round2
import id.lestari.mobile.domain.rupiah
import id.lestari.mobile.domain.totalsOf
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SaleCalculatorTest {
    private val water = Product(
        "w", "Water", 4000.0, priceType = "wholesale", wholesalePrices = listOf(WholesalePrice(12.0, 3600.0), WholesalePrice(24.0, 3400.0)),
    )
    private val soap = Product("s", "Soap", 9999.0, discountType = "percent", discountValue = 5.0)

    @Test
    fun wholesalePriceFollowsTheQuantity() {
        assertEquals(4000.0, CartLine(water, 11.0).unitPrice, 0.0)
        assertEquals(3600.0, CartLine(water, 12.0).unitPrice, 0.0)
        assertEquals(3400.0, CartLine(water, 30.0).unitPrice, 0.0)
    }

    @Test
    fun amountsAddUp() {
        val settings = ShopSettings(
            tax = TaxRule(true, rate = 11.0), serviceCharge = ServiceCharge(true, 5.0), rounding = Rounding(true, "nearest", 100.0),
        )
        val totals = totalsOf(
            listOf(CartLine(water, 12.0), CartLine(soap, 2.0)), Discount("d", "2.000 off", "amount", 2000.0),
            listOf(Fee("f", "Packaging", "amount", 1000.0), Fee("g", "Admin", "percent", 1.0)), settings,
        )
        // 43.200 + (19.998 - 999,90)
        assertEquals(62198.10, totals.subtotal, 0.0)
        assertEquals(3009.91, totals.serviceCharge, 0.0) // 5% of 60.198,10, rounded up from 3.009,905
        assertEquals(6952.88, totals.tax, 0.0)
        assertEquals(listOf(1000.0, 601.98), totals.fees.map { it.amount })
        assertEquals(71800.0, totals.total, 0.0)
        val sum = totals.subtotal - totals.discount + totals.serviceCharge + totals.tax + totals.fees.sumOf { it.amount } + totals.rounding
        assertEquals(totals.total, sum, 0.01)
    }

    @Test
    fun inclusiveTaxIsPartOfTheTotal() {
        val totals = totalsOf(listOf(CartLine(water, 1.0)), null, emptyList(), ShopSettings(tax = TaxRule(true, rate = 11.0, isInclusive = true)))
        assertEquals(4000.0, totals.total, 0.0)
        assertEquals(396.40, totals.tax, 0.0)
    }

    @Test
    fun discountIsAtMostTheSale() {
        val totals = totalsOf(listOf(CartLine(water, 1.0)), Discount("d", "", "amount", 9000.0), emptyList(), ShopSettings())
        assertEquals(0.0, totals.total, 0.0)
    }

    @Test
    fun numbers() {
        assertEquals("Rp 1.250.000", rupiah(1250000.0))
        assertEquals("-Rp 2.000", rupiah(-2000.0))
        assertEquals(1250.5, parseNumber("1.250,5")!!, 0.0)
        assertNull(parseNumber("abc"))
        assertNull(parseNumber(""))
        assertEquals(-1.01, round2(-1.005000001), 0.0)
    }

    @Test
    fun idsAreVersion7AndSortByTime() {
        val ids = (0L..20L).map { newId(1_800_000_000_000 + it) }
        assertEquals(ids, ids.sorted())
        assertTrue(ids.all { UUID.fromString(it).version() == 7 && UUID.fromString(it).variant() == 2 })
    }
}
