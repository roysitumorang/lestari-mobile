package id.lestari.mobile.ui.sales

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.lestari.mobile.R
import id.lestari.mobile.data.model.Sale
import id.lestari.mobile.data.model.SaleReturn
import id.lestari.mobile.data.model.StoreInfo
import id.lestari.mobile.data.model.SyncState
import id.lestari.mobile.domain.number
import id.lestari.mobile.domain.rupiah
import id.lestari.mobile.ui.Navigator
import id.lestari.mobile.ui.Place
import id.lestari.mobile.ui.Screen
import id.lestari.mobile.ui.common.AmountRow
import id.lestari.mobile.ui.common.BigButton
import id.lestari.mobile.ui.common.LestariIcons
import id.lestari.mobile.ui.common.LocalContainer
import id.lestari.mobile.ui.common.Page
import id.lestari.mobile.ui.common.Panel
import id.lestari.mobile.ui.common.dateTime
import id.lestari.mobile.ui.common.form
import id.lestari.mobile.ui.common.query

data class ReceiptData(val sale: Sale, val returns: List<SaleReturn>, val store: StoreInfo, val canReturn: Boolean)

@Composable
fun ReceiptRoute(navigator: Navigator, saleId: String, isNew: Boolean) {
    val context = LocalContext.current
    val printer = LocalContainer.current.printer
    val settings by printer.settings.collectAsStateWithLifecycle()
    val pending by printer.pending.collectAsStateWithLifecycle()
    val data by query(saleId) {
        sales.byId(saleId)?.let { sale -> ReceiptData(sale, sales.returnsOf(sale.id), meta.settings().store, sales.returnable(sale).any { it.left > 0 }) }
    }
    fun print(receipt: ReceiptData) = printer.print(receiptLines(context, receipt.sale, receipt.store, settings.columns))
    var isPrinted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(data) {
        val receipt = data
        if (isNew && receipt != null && !isPrinted && settings.address != null && settings.printsAfterSale) {
            isPrinted = true
            print(receipt)
        }
    }
    ReceiptScreen(
        data, isNew, isPrinting = pending > 0, onBack = { if (isNew) navigator.startOver() else navigator.back() },
        onPrint = { if (settings.address == null) navigator.open(Place.Printer) else data?.let(::print) }, onShare = { data?.let { share(context, receiptText(context, it.sale, it.store)) } },
        onReturn = { navigator.open(Place.Return, saleId) }, onNewSale = { navigator.startOver(Screen(Place.Sell)) },
    )
}

private fun share(context: Context, text: String) =
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))

@Composable
fun ReceiptScreen(data: ReceiptData?, isNew: Boolean, isPrinting: Boolean, onBack: () -> Unit, onPrint: () -> Unit, onShare: () -> Unit, onReturn: () -> Unit, onNewSale: () -> Unit) = Page(
    stringResource(if (isNew) R.string.sale_done else R.string.receipt), onBack,
    actions = {
        IconButton(onPrint, enabled = !isPrinting) { Icon(LestariIcons.Print, stringResource(R.string.print)) }
        IconButton(onShare) { Icon(Icons.Default.Share, stringResource(R.string.share)) }
    },
) { padding ->
    if (data == null) return@Page
    Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        Column(Modifier.form(), Arrangement.spacedBy(12.dp)) {
            if (isNew && data.sale.paymentMethod == "cash") {
                Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(stringResource(R.string.change), color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(rupiah(data.sale.change), color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                }
            }
            if (isNew) BigButton(stringResource(R.string.sale_new), onClick = onNewSale)
            ReceiptPanel(data.sale, data.store)
            data.returns.forEach { ReturnPanel(it) }
            if (!isNew && data.canReturn) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { OutlinedButton(onReturn, Modifier.weight(1f)) { Text(stringResource(R.string.return_goods)) } }
            }
        }
    }
}

@Composable
private fun ReceiptPanel(sale: Sale, store: StoreInfo) = Panel {
    listOfNotNull(store.name.ifEmpty { null }, store.address, store.phone, store.headerNote).forEachIndexed { i, line ->
        Text(
            line, Modifier.align(Alignment.CenterHorizontally), textAlign = TextAlign.Center,
            style = if (i == 0) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodySmall,
        )
    }
    HorizontalDivider()
    AmountRow(sale.receiptNumber, dateTime(sale.createdAt))
    AmountRow(stringResource(R.string.cashier), sale.cashierName)
    if (sale.syncState != SyncState.SENT) {
        Text(
            if (sale.syncState == SyncState.FAILED) sale.syncMessage.orEmpty() else stringResource(R.string.not_sent), style = MaterialTheme.typography.bodySmall,
            color = if (sale.syncState == SyncState.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    HorizontalDivider()
    sale.items.forEach { item ->
        Column {
            Text(item.displayName, style = MaterialTheme.typography.bodyMedium)
            AmountRow(number(item.quantity) + " × " + rupiah(item.unitPrice), rupiah(item.quantity * item.unitPrice))
            if (item.discountAmount > 0) AmountRow(stringResource(R.string.discount), "-" + rupiah(item.discountAmount))
        }
    }
    HorizontalDivider()
    AmountRow(stringResource(R.string.subtotal), rupiah(sale.subtotal))
    if (sale.discountTotal > 0) AmountRow(stringResource(R.string.discount), "-" + rupiah(sale.discountTotal))
    if (sale.serviceCharge > 0) AmountRow(stringResource(R.string.service_charge), rupiah(sale.serviceCharge))
    sale.fees.forEach { AmountRow(it.name, rupiah(it.amount)) }
    if (sale.taxTotal > 0) AmountRow(stringResource(if (sale.taxIsInclusive) R.string.tax_included else R.string.tax, number(sale.taxRate)), rupiah(sale.taxTotal))
    if (sale.rounding != 0.0) AmountRow(stringResource(R.string.rounding), rupiah(sale.rounding))
    AmountRow(stringResource(R.string.total), rupiah(sale.grandTotal), isStrong = true)
    AmountRow(stringResource(paymentName(sale.paymentMethod)), rupiah(sale.paidAmount))
    if (sale.change > 0) AmountRow(stringResource(R.string.change), rupiah(sale.change))
    if (sale.note.isNotEmpty()) Text(stringResource(R.string.note) + ": " + sale.note, style = MaterialTheme.typography.bodySmall)
    store.footerNote?.let { Text(it, Modifier.align(Alignment.CenterHorizontally), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center) }
}

@Composable
private fun ReturnPanel(item: SaleReturn) = Panel(color = MaterialTheme.colorScheme.tertiaryContainer) {
    AmountRow(stringResource(R.string.returned), dateTime(item.createdAt), isStrong = true)
    item.items.forEach { AmountRow(number(it.quantity) + " × " + it.name, rupiah(it.subtotal)) }
    if (item.reason.isNotEmpty()) Text(item.reason, style = MaterialTheme.typography.bodySmall)
    if (item.syncState == SyncState.FAILED) Text(item.syncMessage.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
}

fun paymentName(type: String): Int = when (type) {
    "cash" -> R.string.cash
    "debit" -> R.string.payment_debit
    "credit_card" -> R.string.payment_credit_card
    "qris" -> R.string.payment_qris
    "e_wallet" -> R.string.payment_e_wallet
    "bank_transfer" -> R.string.payment_bank_transfer
    else -> R.string.payment_other
}
