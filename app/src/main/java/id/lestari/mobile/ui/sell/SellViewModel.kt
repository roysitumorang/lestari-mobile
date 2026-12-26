package id.lestari.mobile.ui.sell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.lestari.mobile.data.model.Discount
import id.lestari.mobile.data.model.Fee
import id.lestari.mobile.data.model.Product
import id.lestari.mobile.data.model.Sale
import id.lestari.mobile.data.model.ShopSettings
import id.lestari.mobile.di.AppContainer
import id.lestari.mobile.domain.CartLine
import id.lestari.mobile.domain.SaleTotals
import id.lestari.mobile.domain.newId
import id.lestari.mobile.domain.totalsOf
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class Cart(
    val lines: List<CartLine> = emptyList(),
    val discount: Discount? = null,
    val fees: List<Fee> = emptyList(),
    val note: String = "",
    val settings: ShopSettings = ShopSettings(),
) {
    val totals: SaleTotals by lazy { totalsOf(lines, discount, fees, settings) }
    val quantity: Double get() = lines.sumOf { it.quantity }

    fun quantityOf(product: Product): Double =
        if (product.hasVariants) lines.filter { it.product.parentId == product.id }.sumOf { it.quantity } else lines.find { it.product.id == product.id }?.quantity ?: 0.0
}

/** What came of putting something in the cart. */
sealed interface AddResult {
    data class Added(val product: Product) : AddResult
    data class ChooseVariant(val parent: Product) : AddResult
    data class NotEnough(val product: Product) : AddResult
    data class NotForSale(val product: Product) : AddResult
    data class Unknown(val code: String) : AddResult
}

/** The cart. It follows the products: after a sync its prices are the new ones, and what is gone leaves it. */
class SellViewModel(private val container: AppContainer) : ViewModel() {
    private val mutableCart = MutableStateFlow(Cart())
    val cart: StateFlow<Cart> = mutableCart.asStateFlow()

    init {
        viewModelScope.launch {
            container.database.changes.collect {
                val ids = cart.value.lines.map { it.product.id }
                val (settings, products) = withContext(Dispatchers.IO) { container.meta.settings() to ids.mapNotNull(container.products::byId).associateBy { it.id } }
                mutableCart.update { cart ->
                    cart.copy(
                        // a line added meanwhile is as new as the products
                        lines = cart.lines.mapNotNull { line -> if (line.product.id in ids) products[line.product.id]?.let { line.copy(product = it) } else line },
                        discount = cart.discount?.let { old -> if (old.id.isEmpty()) old else settings.discounts.find { it.id == old.id } },
                        fees = cart.fees.mapNotNull { old -> settings.fees.find { it.id == old.id } },
                        settings = settings,
                    )
                }
            }
        }
    }

    fun add(product: Product): AddResult = when {
        product.hasVariants -> AddResult.ChooseVariant(product)
        !product.isAvailable -> AddResult.NotForSale(product)
        else -> setQuantity(product, cart.value.quantityOf(product) + 1)
    }

    fun addCode(code: String, onResult: (AddResult) -> Unit) {
        viewModelScope.launch {
            val product = withContext(Dispatchers.IO) { container.products.byCode(code) }
            onResult(if (product == null) AddResult.Unknown(code) else add(product))
        }
    }

    /** Zero takes the product out. */
    fun setQuantity(product: Product, quantity: Double): AddResult {
        val isMore = quantity > cart.value.quantityOf(product)
        if (isMore && product.trackStock && quantity > product.stock && !cart.value.settings.store.allowNegativeStock) {
            return AddResult.NotEnough(product)
        }
        mutableCart.update { cart ->
            val isIn = cart.lines.any { it.product.id == product.id }
            cart.copy(
                lines = when {
                    quantity <= 0 -> cart.lines.filter { it.product.id != product.id }
                    isIn -> cart.lines.map { if (it.product.id == product.id) it.copy(quantity = quantity) else it }
                    else -> cart.lines + CartLine(product, quantity)
                },
            )
        }
        return AddResult.Added(product)
    }

    fun setDiscount(discount: Discount?) = mutableCart.update { it.copy(discount = discount) }

    fun toggleFee(fee: Fee) = mutableCart.update { it.copy(fees = if (fee in it.fees) it.fees - fee else it.fees + fee) }

    fun setNote(note: String) = mutableCart.update { it.copy(note = note.take(200)) }

    fun clear() = mutableCart.update { Cart(settings = it.settings) }

    /** Stores the sale and empties the cart. [paid] is what the customer handed over. */
    fun pay(method: String, paid: Double, onDone: (saleId: String) -> Unit) {
        val cart = cart.value
        if (cart.lines.isEmpty()) return
        // emptied first: a second tap finds nothing to pay
        clear()
        viewModelScope.launch {
            val now = Instant.now().truncatedTo(ChronoUnit.MILLIS)
            val totals = cart.totals
            val sale = try {
                withContext(Dispatchers.IO) {
                    val shiftId = container.shifts.open()?.id
                    container.sales.create(now) { number ->
                        Sale(
                            id = newId(), receiptNumber = number, createdAt = now, shiftId = shiftId, paymentMethod = method, items = cart.lines.map { it.toSaleItem() },
                            subtotal = totals.subtotal, discountTotal = totals.discount, serviceCharge = totals.serviceCharge, taxName = totals.taxName, taxRate = totals.taxRate,
                            taxIsInclusive = totals.taxIsInclusive, taxTotal = totals.tax, fees = totals.fees, rounding = totals.rounding, grandTotal = totals.total,
                            paidAmount = paid, note = cart.note.trim(), cashierName = container.session.account.value?.name.orEmpty(),
                        )
                    }
                }
            } catch (e: Exception) {
                mutableCart.value = cart // a full phone, say: nothing was stored
                throw e
            }
            onDone(sale.id)
        }
    }
}
