package id.lestari.mobile.ui.sales

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.lestari.mobile.R
import id.lestari.mobile.data.model.Sale
import id.lestari.mobile.data.model.SyncState
import id.lestari.mobile.domain.rupiah
import id.lestari.mobile.ui.Navigator
import id.lestari.mobile.ui.Place
import id.lestari.mobile.ui.common.EmptyState
import id.lestari.mobile.ui.common.Page
import id.lestari.mobile.ui.common.date
import id.lestari.mobile.ui.common.dateTime
import id.lestari.mobile.ui.common.query
import id.lestari.mobile.ui.common.time
import java.time.LocalDate

@Composable
fun SalesRoute(navigator: Navigator) {
    var day by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var text by rememberSaveable { mutableStateOf("") }
    val date = LocalDate.ofEpochDay(day)
    val found by query(day, text) { sales.find(if (text.isBlank()) date else null, text) }
    SalesScreen(found, date, text, { day = it.toEpochDay() }, { text = it }, navigator::back) { navigator.open(Place.Receipt, it.id) }
}

/** The sales of one day; a search for a receipt number looks at every day. */
@Composable
fun SalesScreen(sales: List<Sale>?, day: LocalDate, text: String, onDay: (LocalDate) -> Unit, onText: (String) -> Unit, onBack: () -> Unit, onOpen: (Sale) -> Unit) = Page(
    stringResource(R.string.sales), onBack,
) { padding ->
    Column(Modifier.padding(padding).fillMaxSize()) {
        OutlinedTextField(
            text, onText, Modifier.fillMaxWidth().padding(horizontal = 16.dp), placeholder = { Text(stringResource(R.string.search_receipt)) },
            leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true, shape = MaterialTheme.shapes.extraLarge,
        )
        if (text.isBlank()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ onDay(day.minusDays(1)) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous_day)) }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(date(day), style = MaterialTheme.typography.titleMedium)
                    val count = sales?.size ?: 0
                    Text(
                        pluralStringResource(R.plurals.sales_count, count, count) + " · " + rupiah(sales.orEmpty().sumOf { it.grandTotal }),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton({ onDay(day.plusDays(1)) }, enabled = day < LocalDate.now()) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_day)) }
            }
        }
        if (sales != null && sales.isEmpty()) EmptyState(stringResource(R.string.sales_none))
        LazyColumn(Modifier.fillMaxSize()) {
            items(sales.orEmpty(), { it.id }) { sale ->
                SaleRow(sale, text.isNotBlank(), Modifier.clickable { onOpen(sale) })
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun SaleRow(sale: Sale, isDateShown: Boolean, modifier: Modifier) = Row(modifier.fillMaxWidth().padding(16.dp, 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) {
        Text(sale.items.joinToString { it.displayName }, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            (if (isDateShown) dateTime(sale.createdAt) else time(sale.createdAt)) + " · " + sale.receiptNumber.substringAfterLast('/') + " · " + stringResource(paymentName(sale.paymentMethod)),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Column(horizontalAlignment = Alignment.End) {
        Text(rupiah(sale.grandTotal), style = MaterialTheme.typography.titleSmall)
        if (sale.syncState != SyncState.SENT) {
            val isFailed = sale.syncState == SyncState.FAILED
            Text(
                stringResource(if (isFailed) R.string.refused else R.string.not_sent), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End,
                color = if (isFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
