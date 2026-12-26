package id.lestari.mobile.ui.sales

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import id.lestari.mobile.R
import id.lestari.mobile.data.local.Returnable
import id.lestari.mobile.data.model.ReturnItem
import id.lestari.mobile.data.model.SaleReturn
import id.lestari.mobile.domain.newId
import id.lestari.mobile.domain.number
import id.lestari.mobile.domain.round2
import id.lestari.mobile.domain.rupiah
import id.lestari.mobile.ui.Navigator
import id.lestari.mobile.ui.common.BigButton
import id.lestari.mobile.ui.common.LestariIcons
import id.lestari.mobile.ui.common.LocalContainer
import id.lestari.mobile.ui.common.Page
import id.lestari.mobile.ui.common.Panel
import id.lestari.mobile.ui.common.form
import id.lestari.mobile.ui.common.query
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ReturnData(val items: List<Returnable>, val hasShift: Boolean)

@Composable
fun ReturnRoute(navigator: Navigator, saleId: String) {
    val container = LocalContainer.current
    val scope = rememberCoroutineScope()
    val data by query(saleId) { ReturnData(sales.byId(saleId)?.let(sales::returnable).orEmpty().filter { it.left > 0 }, shifts.open() != null) }
    ReturnScreen(data, navigator::back) { items, reason ->
        scope.launch {
            withContext(Dispatchers.IO + NonCancellable) {
                container.sales.createReturn(SaleReturn(newId(), saleId, Instant.now(), container.shifts.open()?.id, "cash", reason, items))
            }
            navigator.back()
        }
    }
}

/** Goods that come back; the refund is paid in cash from the drawer of the open shift. */
@Composable
fun ReturnScreen(data: ReturnData?, onBack: () -> Unit, onSave: (List<ReturnItem>, String) -> Unit) {
    val quantities = remember { mutableStateMapOf<String, Double>() }
    var reason by rememberSaveable { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }
    val items = data?.items.orEmpty().mapNotNull { item -> quantities[item.productId]?.takeIf { it > 0 }?.let { ReturnItem(item.productId, item.name, it, item.unitPrice) } }
    val hasShift = data?.hasShift != false
    Page(
        stringResource(R.string.return_goods), onBack,
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shadowElevation = 8.dp) {
                BigButton(
                    stringResource(R.string.refund_amount, rupiah(round2(items.sumOf { it.subtotal }))), Modifier.navigationBarsPadding().imePadding().padding(16.dp),
                    items.isNotEmpty() && hasShift && !isSaving,
                ) { isSaving = true; onSave(items, reason.trim()) }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
            Column(Modifier.form(), Arrangement.spacedBy(12.dp)) {
                Text(stringResource(if (hasShift) R.string.return_help else R.string.return_needs_shift), color = MaterialTheme.colorScheme.onSurfaceVariant)
                data?.items.orEmpty().forEach { item ->
                    val quantity = quantities[item.productId] ?: 0.0
                    Panel {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.bodyLarge)
                                Text(stringResource(R.string.return_left, number(item.left), rupiah(item.unitPrice)), style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton({ quantities[item.productId] = maxOf(quantity - 1, 0.0) }, enabled = quantity > 0) { Icon(LestariIcons.Minus, stringResource(R.string.less)) }
                            Text(number(quantity), style = MaterialTheme.typography.titleMedium)
                            IconButton({ quantities[item.productId] = minOf(quantity + 1, item.left) }, enabled = quantity < item.left) { Icon(Icons.Default.Add, stringResource(R.string.more)) }
                        }
                    }
                }
                OutlinedTextField(reason, { reason = it.take(200) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.reason)) })
            }
        }
    }
}
