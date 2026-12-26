package id.lestari.mobile.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.lestari.mobile.R
import id.lestari.mobile.data.local.Unsent
import id.lestari.mobile.data.model.Account
import id.lestari.mobile.ui.Place
import id.lestari.mobile.ui.Screen
import id.lestari.mobile.ui.common.Initials
import id.lestari.mobile.ui.common.LestariIcons
import id.lestari.mobile.ui.common.dateTime
import java.time.Instant

data class DrawerData(val unsent: Unsent, val failures: List<String>, val lastSync: Instant?)

/** The menu at the side: who is working, the sync, and the main pages. */
@Composable
fun DrawerMenu(account: Account, data: DrawerData?, sync: SyncUiState, current: Screen, onOpen: (Screen) -> Unit, onSync: () -> Unit) = ModalDrawerSheet(Modifier.widthIn(max = 320.dp)) {
    val isOwner = account.role == "owner"
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            Initials(account.name, Modifier.size(52.dp).clip(CircleShape))
            Column {
                Text(account.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    stringResource(if (isOwner) R.string.role_owner else R.string.cashier) + account.storeName.ifEmpty { null }?.let { " · $it" }.orEmpty(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        SyncRow(data, sync, onSync)
        HorizontalDivider(Modifier.padding(vertical = 4.dp))
        if (isOwner) Entry(LestariIcons.Box, stringResource(R.string.m_management), current.place == Place.Manage) { onOpen(Screen(Place.Manage)) }
        Entry(Icons.Default.ShoppingCart, stringResource(R.string.sell), current.place == Place.Sell) { onOpen(Screen(Place.Sell)) }
        Entry(LestariIcons.Receipt, stringResource(R.string.sales), current.place == Place.Sales) { onOpen(Screen(Place.Sales)) }
        if (isOwner) {
            Entry(LestariIcons.Chart, stringResource(R.string.m_reports), current.place == Place.Reports) { onOpen(Screen(Place.Reports)) }
        } else {
            Entry(LestariIcons.Box, stringResource(R.string.products), current.place == Place.Products) { onOpen(Screen(Place.Products)) }
        }
        Entry(LestariIcons.Drawer, stringResource(R.string.shift), current.place == Place.Shift) { onOpen(Screen(Place.Shift)) }
        if (isOwner) Entry(Icons.Default.Notifications, stringResource(R.string.m_notifications), current.id == "notifications") { onOpen(Screen(Place.List, "notifications")) }
        Entry(Icons.Default.Settings, stringResource(R.string.settings), current.place == Place.Settings) { onOpen(Screen(Place.Settings)) }
    }
}

@Composable
private fun Entry(icon: ImageVector, text: String, isCurrent: Boolean, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).heightIn(min = 52.dp).padding(horizontal = 8.dp), Arrangement.spacedBy(20.dp), Alignment.CenterVertically,
) {
    Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium)
}

@Composable
private fun SyncRow(data: DrawerData?, sync: SyncUiState, onSync: () -> Unit) = Column(Modifier.padding(horizontal = 8.dp)) {
    val unsent = data?.unsent?.total ?: 0
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.m_latest_data_update), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Text(data?.lastSync?.let { dateTime(it) } ?: stringResource(R.string.sync_never), style = MaterialTheme.typography.bodyLarge)
            Text(
                if (unsent == 0) stringResource(R.string.sync_all_sent) else pluralStringResource(R.plurals.sync_unsent, unsent, unsent),
                color = if (unsent == 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium,
            )
        }
        IconButton(onSync, enabled = !sync.isBusy) {
            if (sync.isBusy) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp) else Icon(Icons.Default.Refresh, stringResource(R.string.sync_action), tint = MaterialTheme.colorScheme.primary)
        }
    }
    val error = sync.message ?: sync.error?.let { stringResource(it) }
    if (error != null) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
    if (data != null && data.failures.isNotEmpty()) {
        Text(stringResource(R.string.sync_refused), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleSmall)
        data.failures.forEach { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}
