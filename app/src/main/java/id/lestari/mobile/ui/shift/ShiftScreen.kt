package id.lestari.mobile.ui.shift

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.lestari.mobile.R
import id.lestari.mobile.data.model.CashDrawer
import id.lestari.mobile.data.model.Denominations
import id.lestari.mobile.data.model.Shift
import id.lestari.mobile.data.model.total
import id.lestari.mobile.di.AppContainer
import id.lestari.mobile.domain.round2
import id.lestari.mobile.domain.rupiah
import id.lestari.mobile.ui.Navigator
import id.lestari.mobile.ui.Place
import id.lestari.mobile.ui.Screen
import id.lestari.mobile.ui.common.AmountRow
import id.lestari.mobile.ui.common.BigButton
import id.lestari.mobile.ui.common.EmptyState
import id.lestari.mobile.ui.common.LocalContainer
import id.lestari.mobile.ui.common.MoneyField
import id.lestari.mobile.ui.common.Page
import id.lestari.mobile.ui.common.Panel
import id.lestari.mobile.ui.common.dateTime
import id.lestari.mobile.ui.common.form
import id.lestari.mobile.ui.common.query
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ShiftData(val open: Shift?, val recent: List<Shift>, val drawers: List<CashDrawer>)

/** Runs a write to the end, also when the screen is left meanwhile. */
@Composable
private fun rememberWrite(): (AppContainer.() -> Unit) -> Unit {
    val container = LocalContainer.current
    val scope = rememberCoroutineScope()
    return { block -> scope.launch { withContext(Dispatchers.IO + NonCancellable) { container.block() } } }
}

@Composable
fun ShiftRoute(navigator: Navigator) {
    val data by query { ShiftData(shifts.open(), shifts.recent(10), meta.settings().cashDrawers) }
    val write = rememberWrite()
    ShiftScreen(
        data, navigator::back,
        onStart = { drawer, counts ->
            write { if (shifts.open() == null) shifts.start(drawer, counts, Instant.now()) }
        },
        onExpense = { shift, amount, description -> write { shifts.addExpense(shift.id, amount, description, Instant.now()) } },
        onDeleteExpense = { shift, id -> write { shifts.deleteExpense(shift.id, id) } },
        onSell = { navigator.startOver(Screen(Place.Sell)) },
        onClose = { navigator.open(Place.ShiftClose) },
    )
}

@Composable
fun ShiftScreen(
    data: ShiftData?,
    onBack: () -> Unit,
    onStart: (CashDrawer, Denominations) -> Unit,
    onExpense: (Shift, Double, String) -> Unit,
    onDeleteExpense: (Shift, String) -> Unit,
    onSell: () -> Unit,
    onClose: () -> Unit,
) = Page(stringResource(R.string.shift), onBack) { padding ->
    if (data == null) return@Page
    if (data.open == null && data.drawers.isEmpty()) {
        EmptyState(stringResource(R.string.shift_no_drawer), Modifier.padding(padding))
        return@Page
    }
    Column(Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        Column(Modifier.form(), Arrangement.spacedBy(12.dp)) {
            if (data.open == null) OpenForm(data.drawers, onStart) else OpenShift(data.open, onExpense, onDeleteExpense, onSell, onClose)
            if (data.recent.isNotEmpty()) {
                Text(stringResource(R.string.shift_recent), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleMedium)
                data.recent.forEach { ClosedShift(it) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OpenForm(drawers: List<CashDrawer>, onStart: (CashDrawer, Denominations) -> Unit) {
    var counts by rememberSaveable(stateSaver = DenominationsSaver) { mutableStateOf(emptyMap()) }
    var drawerId by rememberSaveable { mutableStateOf(drawers.first().id) }
    var isStarting by remember { mutableStateOf(false) }
    val drawer = drawers.find { it.id == drawerId } ?: drawers.first()
    Text(stringResource(R.string.shift_open_help), color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (drawers.size > 1) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { drawers.forEach { FilterChip(it.id == drawer.id, { drawerId = it.id }, { Text(it.name) }) } }
    }
    DenominationForm(counts) { counts = it }
    BigButton(stringResource(R.string.shift_open_with, rupiah(counts.total())), enabled = !isStarting) { isStarting = true; onStart(drawer, counts) }
}

@Composable
private fun OpenShift(shift: Shift, onExpense: (Shift, Double, String) -> Unit, onDeleteExpense: (Shift, String) -> Unit, onSell: () -> Unit, onClose: () -> Unit) {
    var isAdding by remember { mutableStateOf(false) }
    Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        Text(stringResource(R.string.expected_cash), color = MaterialTheme.colorScheme.onPrimaryContainer)
        Text(rupiah(shift.expectedCash), color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(shift.cashDrawerName + " · " + stringResource(R.string.home_shift_since, dateTime(shift.openedAt)), color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
    Panel {
        CashRows(shift)
        HorizontalDivider()
        AmountRow(pluralStringResource(R.plurals.sales_count, shift.salesCount, shift.salesCount), rupiah(shift.salesTotal))
    }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.expenses), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            TextButton({ isAdding = true }) { Text(stringResource(R.string.expense_add)) }
        }
        shift.expenses.forEach { expense ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                AmountRow(expense.description, rupiah(expense.amount), Modifier.weight(1f))
                IconButton({ onDeleteExpense(shift, expense.id) }) { Icon(Icons.Default.Delete, stringResource(R.string.remove)) }
            }
        }
    }
    BigButton(stringResource(R.string.sell), onClick = onSell)
    OutlinedButton(onClose, Modifier.fillMaxWidth()) { Text(stringResource(R.string.shift_close)) }
    if (isAdding) ExpenseDialog({ isAdding = false }) { amount, description -> onExpense(shift, amount, description) }
}

@Composable
private fun CashRows(shift: Shift) {
    AmountRow(stringResource(R.string.opening_cash), rupiah(shift.openingCash))
    AmountRow(stringResource(R.string.cash_sales), rupiah(shift.cashSales))
    AmountRow(stringResource(R.string.cash_refunds), rupiah(-shift.cashRefunds))
    AmountRow(stringResource(R.string.expenses), rupiah(-shift.expenseTotal))
    AmountRow(stringResource(R.string.expected_cash), rupiah(shift.expectedCash), isStrong = true)
}

@Composable
private fun ExpenseDialog(onDismiss: () -> Unit, onSave: (Double, String) -> Unit) {
    var amount by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismiss,
        title = { Text(stringResource(R.string.expense_add)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                MoneyField(amount, { amount = it }, stringResource(R.string.amount))
                OutlinedTextField(description, { description = it.take(200) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.expense_for)) }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton({ onDismiss(); onSave(amount.toDouble(), description.trim()) }, enabled = amount.isNotEmpty() && description.isNotBlank()) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun ClosedShift(shift: Shift) = Panel {
    Text(dateTime(shift.openedAt) + " – " + shift.closedAt?.let { dateTime(it) }.orEmpty(), style = MaterialTheme.typography.titleSmall)
    CashRows(shift)
    AmountRow(stringResource(R.string.counted_cash), rupiah(shift.actualCash))
    val difference = round2(shift.actualCash - shift.expectedCash)
    if (difference != 0.0) AmountRow(stringResource(R.string.difference) + ": " + shift.differenceReason, rupiah(difference), color = MaterialTheme.colorScheme.error)
}

@Composable
fun ShiftCloseRoute(navigator: Navigator) {
    val shift by query { shifts.open() }
    val write = rememberWrite()
    ShiftCloseScreen(shift, navigator::back) { open, counts, reason ->
        write { shifts.close(open, counts, reason, Instant.now()) }
        navigator.back()
    }
}

/** Closing: the drawer is counted, and a count that isn't the expected cash needs a reason. */
@Composable
fun ShiftCloseScreen(shift: Shift?, onBack: () -> Unit, onClose: (Shift, Denominations, String) -> Unit) = Page(stringResource(R.string.shift_close), onBack) { padding ->
    if (shift == null) return@Page
    var counts by rememberSaveable(stateSaver = DenominationsSaver) { mutableStateOf(emptyMap()) }
    var reason by rememberSaveable { mutableStateOf("") }
    val difference = round2(counts.total() - shift.expectedCash)
    Column(Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        Column(Modifier.form(), Arrangement.spacedBy(12.dp)) {
            Panel { CashRows(shift) }
            DenominationForm(counts) { counts = it }
            val isEqual = difference == 0.0
            Panel(color = if (isEqual) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer) {
                val color = if (isEqual) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer
                AmountRow(stringResource(R.string.difference), rupiah(difference), isStrong = true, color = color)
                Text(stringResource(if (isEqual) R.string.difference_none else R.string.difference_help), color = color, style = MaterialTheme.typography.bodySmall)
            }
            if (!isEqual) OutlinedTextField(reason, { reason = it.take(300) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.difference_reason)) })
            BigButton(stringResource(R.string.shift_close), enabled = isEqual || reason.isNotBlank()) { onClose(shift, counts, if (isEqual) "" else reason.trim()) }
        }
    }
}
