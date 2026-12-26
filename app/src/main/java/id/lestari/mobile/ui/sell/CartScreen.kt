package id.lestari.mobile.ui.sell

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.lestari.mobile.R
import id.lestari.mobile.data.model.Discount
import id.lestari.mobile.data.model.Fee
import id.lestari.mobile.data.model.Product
import id.lestari.mobile.domain.CartLine
import id.lestari.mobile.domain.SaleTotals
import id.lestari.mobile.domain.number
import id.lestari.mobile.domain.parseNumber
import id.lestari.mobile.domain.rupiah
import id.lestari.mobile.ui.Navigator
import id.lestari.mobile.ui.Place
import id.lestari.mobile.ui.common.AmountRow
import id.lestari.mobile.ui.common.BigButton
import id.lestari.mobile.ui.common.ConfirmDialog
import id.lestari.mobile.ui.common.EmptyState
import id.lestari.mobile.ui.common.Initials
import id.lestari.mobile.ui.common.LestariIcons
import id.lestari.mobile.ui.common.MoneyField
import id.lestari.mobile.ui.common.Page
import id.lestari.mobile.ui.common.Panel

@Composable
fun CartRoute(navigator: Navigator, viewModel: SellViewModel) {
    val cart by viewModel.cart.collectAsStateWithLifecycle()
    val say = rememberSay()
    CartScreen(
        cart, { product, quantity -> say(viewModel.setQuantity(product, quantity)) }, viewModel::setDiscount, viewModel::toggleFee, viewModel::setNote,
        onClear = { viewModel.clear(); navigator.back() }, onBack = navigator::back, onPay = { navigator.open(Place.Pay) },
    )
}

@Composable
fun CartScreen(
    cart: Cart,
    onQuantity: (Product, Double) -> Unit,
    onDiscount: (Discount?) -> Unit,
    onFee: (Fee) -> Unit,
    onNote: (String) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
    onPay: () -> Unit,
) {
    var isClearing by remember { mutableStateOf(false) }
    var edited by remember { mutableStateOf<CartLine?>(null) }
    var isOtherDiscount by remember { mutableStateOf(false) }
    Page(
        if (cart.lines.isEmpty()) stringResource(R.string.cart) else rupiah(cart.totals.total), onBack,
        actions = { if (cart.lines.isNotEmpty()) IconButton({ isClearing = true }) { Icon(Icons.Default.Delete, stringResource(R.string.cart_clear)) } },
        bottomBar = {
            if (cart.lines.isNotEmpty()) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shadowElevation = 8.dp) {
                    BigButton(stringResource(R.string.pay_amount, rupiah(cart.totals.total)), Modifier.navigationBarsPadding().padding(16.dp), onClick = onPay)
                }
            }
        },
    ) { padding ->
        if (cart.lines.isEmpty()) {
            EmptyState(stringResource(R.string.cart_empty), Modifier.padding(padding))
            return@Page
        }
        LazyColumn(Modifier.padding(padding).fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(cart.lines, { _, line -> line.product.id }) { i, line -> LineRow(i + 1, line, { onQuantity(line.product, 0.0) }) { edited = line } }
            item { Extras(cart, onDiscount, { isOtherDiscount = true }, onFee, onNote) }
            item { Panel(Modifier.padding(bottom = 16.dp)) { TotalRows(cart.totals) } }
        }
    }
    if (isClearing) ConfirmDialog(stringResource(R.string.cart_clear), stringResource(R.string.cart_clear_confirm), stringResource(R.string.cart_clear), { isClearing = false }, onClear)
    edited?.let { line -> QuantityDialog(line, { edited = null }) { onQuantity(line.product, it) } }
    if (isOtherDiscount) AmountDialog(stringResource(R.string.discount), { isOtherDiscount = false }) { onDiscount(Discount("", rupiah(it), "amount", it)) }
}

/** A line of the cart; tapping it changes the quantity. */
@Composable
private fun LineRow(place: Int, line: CartLine, onRemove: () -> Unit, onEdit: () -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(onClick = onEdit).padding(vertical = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    Text(place.toString(), style = MaterialTheme.typography.titleLarge)
    Initials(line.product.name, Modifier.clip(CircleShape))
    Column(Modifier.weight(1f)) {
        Text(line.product.displayName, style = MaterialTheme.typography.titleMedium)
        Text(
            number(line.quantity) + " x " + rupiah(line.unitPrice) + " = " + rupiah(line.quantity * line.unitPrice), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
        )
        if (line.discount > 0) Text(stringResource(R.string.discount) + " -" + rupiah(line.discount), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
    }
    IconButton(onRemove) { Icon(Icons.Default.Delete, stringResource(R.string.remove), tint = MaterialTheme.colorScheme.error) }
}

@Composable
private fun Extras(cart: Cart, onDiscount: (Discount?) -> Unit, onOtherDiscount: () -> Unit, onFee: (Fee) -> Unit, onNote: (String) -> Unit) = Panel {
    Text(stringResource(R.string.discount), style = MaterialTheme.typography.titleSmall)
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
        FilterChip(cart.discount == null, { onDiscount(null) }, { Text(stringResource(R.string.none)) })
        cart.settings.discounts.forEach { FilterChip(cart.discount?.id == it.id, { onDiscount(it) }, { Text(it.name) }) }
        val other = cart.discount?.takeIf { it.id.isEmpty() }
        FilterChip(other != null, onOtherDiscount, { Text(other?.name ?: stringResource(R.string.other_amount)) })
    }
    if (cart.settings.fees.isNotEmpty()) {
        Text(stringResource(R.string.fees), style = MaterialTheme.typography.titleSmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            cart.settings.fees.forEach { FilterChip(it in cart.fees, { onFee(it) }, { Text(it.name) }) }
        }
    }
    OutlinedTextField(cart.note, onNote, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.note)) }, maxLines = 3)
}

@Composable
fun TotalRows(totals: SaleTotals) {
    AmountRow(stringResource(R.string.subtotal), rupiah(totals.subtotal))
    if (totals.discount > 0) AmountRow(stringResource(R.string.discount), "-" + rupiah(totals.discount))
    if (totals.serviceCharge > 0) AmountRow(stringResource(R.string.service_charge), rupiah(totals.serviceCharge))
    totals.fees.forEach { AmountRow(it.name, rupiah(it.amount)) }
    if (totals.tax > 0) AmountRow(stringResource(if (totals.taxIsInclusive) R.string.tax_included else R.string.tax, number(totals.taxRate)), rupiah(totals.tax))
    if (totals.rounding != 0.0) AmountRow(stringResource(R.string.rounding), rupiah(totals.rounding))
    AmountRow(stringResource(R.string.total), rupiah(totals.total), isStrong = true)
}

@Composable
private fun QuantityDialog(line: CartLine, onDismiss: () -> Unit, onSave: (Double) -> Unit) {
    var text by rememberSaveable { mutableStateOf(number(line.quantity)) }
    val quantity = parseNumber(text)?.takeIf { it > 0 }
    AlertDialog(
        onDismiss,
        title = { Text(line.product.displayName) },
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ text = number((quantity ?: 2.0) - 1) }, enabled = quantity == null || quantity > 1) { Icon(LestariIcons.Minus, stringResource(R.string.less)) }
                OutlinedTextField(
                    text, { text = it }, Modifier.weight(1f), label = { Text(stringResource(R.string.quantity)) }, singleLine = true, isError = quantity == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                IconButton({ text = number((quantity ?: 0.0) + 1) }) { Icon(Icons.Default.Add, stringResource(R.string.more)) }
            }
        },
        confirmButton = { TextButton({ onDismiss(); quantity?.let(onSave) }, enabled = quantity != null) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun AmountDialog(title: String, onDismiss: () -> Unit, onSave: (Double) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismiss,
        title = { Text(title) },
        text = { MoneyField(text, { text = it }, stringResource(R.string.amount)) },
        confirmButton = { TextButton({ onDismiss(); onSave(text.toDouble()) }, enabled = text.isNotEmpty()) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
