package id.lestari.mobile.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.lestari.mobile.R
import id.lestari.mobile.data.local.Unsent
import id.lestari.mobile.data.model.Account
import id.lestari.mobile.data.model.Shift
import id.lestari.mobile.domain.rupiah
import id.lestari.mobile.ui.Navigator
import id.lestari.mobile.ui.Place
import id.lestari.mobile.ui.common.LestariIcons
import id.lestari.mobile.ui.common.Page
import id.lestari.mobile.ui.common.Panel
import id.lestari.mobile.ui.common.dateTime
import id.lestari.mobile.ui.common.query
import java.time.Instant
import java.time.LocalDate

data class HomeData(val shift: Shift?, val unsent: Unsent, val failures: List<String>, val lastSync: Instant?, val salesCount: Int, val salesTotal: Double)

@Composable
fun HomeRoute(navigator: Navigator, account: Account, sync: SyncViewModel) {
    val data by query {
        val today = sales.find(LocalDate.now(), limit = 10_000)
        HomeData(shifts.open(), syncStore.unsent(), syncStore.failures(), meta.lastSync, today.size, today.sumOf { it.grandTotal })
    }
    val state by sync.state.collectAsStateWithLifecycle()
    HomeScreen(account, data, state, navigator::open, sync::sync)
}

@Composable
fun HomeScreen(account: Account, data: HomeData?, sync: SyncUiState, onOpen: (Place) -> Unit, onSync: () -> Unit) = Page(
    account.storeName.ifEmpty { stringResource(R.string.app_name) }, null,
    actions = { IconButton({ onOpen(Place.Settings) }) { Icon(Icons.Default.Settings, stringResource(R.string.settings)) } },
) { padding ->
    Column(Modifier.padding(padding).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 720.dp), Arrangement.spacedBy(12.dp)) {
            Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                Text(stringResource(R.string.home_today, account.name), color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(
                    rupiah(data?.salesTotal ?: 0.0), color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    pluralStringResource(R.plurals.sales_count, data?.salesCount ?: 0, data?.salesCount ?: 0) + " · " +
                        if (data?.shift == null) stringResource(R.string.home_no_shift) else stringResource(R.string.home_shift_since, dateTime(data.shift.openedAt)),
                    color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.bodyMedium,
                )
            }
            SyncPanel(data, sync, onSync)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile(Icons.Default.ShoppingCart, stringResource(R.string.sell), Modifier.weight(1f), true) { onOpen(Place.Sell) }
                Tile(LestariIcons.Drawer, stringResource(R.string.shift), Modifier.weight(1f)) { onOpen(Place.Shift) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile(LestariIcons.Receipt, stringResource(R.string.sales), Modifier.weight(1f)) { onOpen(Place.Sales) }
                Tile(LestariIcons.Box, stringResource(R.string.products), Modifier.weight(1f)) { onOpen(Place.Products) }
            }
        }
    }
}

@Composable
private fun SyncPanel(data: HomeData?, sync: SyncUiState, onSync: () -> Unit) = Panel {
    val unsent = data?.unsent?.total ?: 0
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(
                if (unsent == 0) stringResource(R.string.sync_all_sent) else pluralStringResource(R.plurals.sync_unsent, unsent, unsent),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                data?.lastSync?.let { stringResource(R.string.sync_last, dateTime(it)) } ?: stringResource(R.string.sync_never),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
            )
        }
        FilledTonalButton(onSync, enabled = !sync.isBusy) {
            if (sync.isBusy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Icon(Icons.Default.Refresh, null, Modifier.size(18.dp))
            Text(stringResource(if (sync.isBusy) R.string.sync_busy else R.string.sync_action), Modifier.padding(start = 8.dp))
        }
    }
    val error = sync.message ?: sync.error?.let { stringResource(it) }
    if (error != null) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
    if (data != null && data.failures.isNotEmpty()) {
        Text(stringResource(R.string.sync_refused), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleSmall)
        data.failures.forEach { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun Tile(icon: ImageVector, label: String, modifier: Modifier, isMain: Boolean = false, onClick: () -> Unit) = Card(
    onClick, modifier.height(112.dp), shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(if (isMain) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow),
) {
    Column(Modifier.padding(16.dp).weight(1f), Arrangement.SpaceBetween) {
        Icon(icon, null, Modifier.size(32.dp))
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}
