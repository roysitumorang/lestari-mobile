package id.lestari.mobile.data.model

import id.lestari.mobile.domain.round2
import java.time.Instant

/** A price from a minimum quantity on. */
data class WholesalePrice(val minQuantity: Double, val price: Double)

/**
 * A product as the phone keeps it. A product with [hasVariants] is a parent: the cashier chooses one of its variants, which
 * are products with its id in [parentId]. Its [stock] and [sellingPrice] are the sum and the lowest of its variants.
 */
data class Product(
    val id: String,
    val name: String,
    val sellingPrice: Double,
    val parentId: String? = null,
    val variantName: String? = null,
    val hasVariants: Boolean = false,
    val itemType: String = "product",
    val sku: String = "",
    val barcode: String? = null,
    val categoryId: String? = null,
    val unit: String? = null,
    val priceType: String = "single",
    val discountType: String? = null,
    val discountValue: Double? = null,
    val wholesalePrices: List<WholesalePrice> = emptyList(),
    val trackStock: Boolean = false,
    val stock: Double = 0.0,
    val minimumStock: Double? = null,
    val isAvailable: Boolean = true,
) {
    val displayName: String get() = if (variantName == null) name else "$name / $variantName"

    val isLow: Boolean get() = trackStock && (stock <= 0 || minimumStock != null && stock <= minimumStock)
}

data class Category(val id: String, val name: String)

data class Discount(val id: String, val name: String, val type: String, val value: Double)

data class Fee(val id: String, val name: String, val amountType: String, val amount: Double)

data class PaymentMethod(val id: String, val name: String, val type: String)

data class CashDrawer(val id: String, val name: String)

data class TaxRule(val isEnabled: Boolean = false, val name: String = "Default tax", val rate: Double = 0.0, val isInclusive: Boolean = false)

data class ServiceCharge(val isEnabled: Boolean = false, val rate: Double = 0.0)

data class Rounding(val isEnabled: Boolean = false, val mode: String = "nearest", val multiple: Double = 0.0)

data class StoreInfo(
    val name: String = "",
    val address: String? = null,
    val phone: String? = null,
    val allowNegativeStock: Boolean = false,
    val headerNote: String? = null,
    val footerNote: String? = null,
)

/** The short lists and settings of the last download. */
data class ShopSettings(
    val store: StoreInfo = StoreInfo(),
    val tax: TaxRule = TaxRule(),
    val serviceCharge: ServiceCharge = ServiceCharge(),
    val rounding: Rounding = Rounding(),
    val categories: List<Category> = emptyList(),
    val discounts: List<Discount> = emptyList(),
    val fees: List<Fee> = emptyList(),
    val paymentMethods: List<PaymentMethod> = emptyList(),
    val cashDrawers: List<CashDrawer> = emptyList(),
)

data class SaleItem(
    val productId: String,
    val productName: String,
    val variantName: String?,
    val quantity: Double,
    val unitPrice: Double,
    val discountAmount: Double,
) {
    val displayName: String get() = if (variantName == null) productName else "$productName / $variantName"
}

data class SaleFee(val name: String, val amount: Double)

/** Whether the server has a record. [FAILED]: it refused it; the phone keeps it and sends it again next time. */
enum class SyncState { PENDING, SENT, FAILED }

data class Sale(
    val id: String,
    val receiptNumber: String,
    val createdAt: Instant,
    val shiftId: String?,
    val paymentMethod: String,
    val items: List<SaleItem>,
    val subtotal: Double,
    val discountTotal: Double,
    val serviceCharge: Double,
    val taxName: String,
    val taxRate: Double,
    val taxIsInclusive: Boolean,
    val taxTotal: Double,
    val fees: List<SaleFee>,
    val rounding: Double,
    val grandTotal: Double,
    val paidAmount: Double,
    val note: String,
    val cashierName: String,
    val syncState: SyncState = SyncState.PENDING,
    val syncMessage: String? = null,
) {
    val change: Double get() = maxOf(paidAmount - grandTotal, 0.0)
}

data class ReturnItem(val productId: String, val name: String, val quantity: Double, val unitPrice: Double) {
    val subtotal: Double get() = round2(quantity * unitPrice)
}

data class SaleReturn(
    val id: String,
    val saleId: String,
    val createdAt: Instant,
    val shiftId: String?,
    val refundMethod: String,
    val reason: String,
    val items: List<ReturnItem>,
    val syncState: SyncState = SyncState.PENDING,
    val syncMessage: String? = null,
) {
    val refundAmount: Double get() = items.sumOf { it.subtotal }
}

data class Expense(val id: String, val createdAt: Instant, val amount: Double, val description: String)

/** How many of each note and coin are in the drawer, by value. */
typealias Denominations = Map<Long, Long>

data class Shift(
    val id: String,
    val cashDrawerId: String,
    val cashDrawerName: String,
    val openedAt: Instant,
    val openingCash: Double,
    val openingDenominations: Denominations,
    val expenses: List<Expense> = emptyList(),
    val cashSales: Double = 0.0,
    val cashRefunds: Double = 0.0,
    val salesCount: Int = 0,
    val salesTotal: Double = 0.0,
    val closedAt: Instant? = null,
    val expectedAtClosing: Double = 0.0,
    val actualCash: Double = 0.0,
    val closingDenominations: Denominations = emptyMap(),
    val differenceReason: String = "",
    val syncState: SyncState = SyncState.PENDING,
    val syncMessage: String? = null,
) {
    val expenseTotal: Double get() = expenses.sumOf { it.amount }

    /** What should be in the drawer now. */
    val expectedCash: Double
        get() = if (closedAt != null) expectedAtClosing else round2(openingCash + cashSales - cashRefunds - expenseTotal)
}

/** The rupiah notes and coins, largest first. */
val DENOMINATIONS = listOf(100_000L, 50_000L, 20_000L, 10_000L, 5_000L, 2_000L, 1_000L, 500L, 200L, 100L)

fun Denominations.total(): Double = entries.sumOf { it.key * it.value }.toDouble()

data class Account(val userId: String, val name: String, val email: String, val role: String, val storeName: String, val branchId: String, val branchName: String)
