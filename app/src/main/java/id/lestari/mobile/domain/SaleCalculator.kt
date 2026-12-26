package id.lestari.mobile.domain

import id.lestari.mobile.data.model.Discount
import id.lestari.mobile.data.model.Fee
import id.lestari.mobile.data.model.Product
import id.lestari.mobile.data.model.Rounding
import id.lestari.mobile.data.model.SaleFee
import id.lestari.mobile.data.model.SaleItem
import id.lestari.mobile.data.model.ShopSettings
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min

data class CartLine(val product: Product, val quantity: Double) {
    /** The price of one: a wholesale tier replaces the regular price. */
    val unitPrice: Double
        get() = if (product.priceType == "wholesale") {
            product.wholesalePrices.filter { quantity >= it.minQuantity }.maxByOrNull { it.minQuantity }?.price ?: product.sellingPrice
        } else {
            product.sellingPrice
        }

    val gross: Double get() = round2(unitPrice * quantity)

    val discount: Double get() = discountOf(product.discountType, product.discountValue, gross)

    val subtotal: Double get() = round2(gross - discount)

    fun toSaleItem() = SaleItem(product.id, product.name, product.variantName, quantity, unitPrice, discount)
}

/** The amounts of a sale, worked out like the server does (services/sale_service.go). */
data class SaleTotals(
    val subtotal: Double,
    val discount: Double,
    val serviceCharge: Double,
    val taxName: String,
    val taxRate: Double,
    val taxIsInclusive: Boolean,
    val tax: Double,
    val fees: List<SaleFee>,
    val rounding: Double,
    val total: Double,
)

/** A percentage of [base], or a fixed amount that is at most [base]. */
fun discountOf(type: String?, value: Double?, base: Double): Double = when {
    type == null || value == null -> 0.0
    type == "percent" -> min(round2(base * value / 100), base)
    else -> min(value, base)
}

/** @param discount on the whole sale */
fun totalsOf(lines: List<CartLine>, discount: Discount?, fees: List<Fee>, settings: ShopSettings): SaleTotals {
    val subtotal = round2(lines.sumOf { it.subtotal })
    val discountTotal = round2(discountOf(discount?.type, discount?.value, subtotal))
    val net = subtotal - discountTotal
    val service = settings.serviceCharge.let { if (it.isEnabled) round2(net * it.rate / 100) else 0.0 }
    val rule = settings.tax.takeIf { it.isEnabled && it.rate > 0 }
    val taxable = net + service
    val tax = when {
        rule == null -> 0.0
        rule.isInclusive -> round2(taxable - taxable / (1 + rule.rate / 100))
        else -> round2(taxable * rule.rate / 100)
    }
    val saleFees = fees.map { SaleFee(it.name, if (it.amountType == "percent") round2(net * it.amount / 100) else it.amount) }
    val total = net + service + saleFees.sumOf { it.amount } + if (rule?.isInclusive == false) tax else 0.0
    val rounding = roundingOf(total, settings.rounding)
    return SaleTotals(
        subtotal, discountTotal, service, rule?.name.orEmpty(), rule?.rate ?: 0.0, rule?.isInclusive == true, tax, saleFees, rounding, round2(total + rounding),
    )
}

private fun roundingOf(total: Double, setting: Rounding): Double {
    if (!setting.isEnabled || setting.multiple <= 0) {
        return 0.0
    }
    val parts = total / setting.multiple
    val rounded = when (setting.mode) {
        "up" -> ceil(parts)
        "down" -> floor(parts)
        else -> floor(parts + 0.5)
    } * setting.multiple
    return round2(rounded - total)
}
