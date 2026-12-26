package id.lestari.mobile.ui.manage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import id.lestari.mobile.R
import id.lestari.mobile.data.local.map
import id.lestari.mobile.data.local.obj
import id.lestari.mobile.domain.number
import id.lestari.mobile.domain.rupiah
import id.lestari.mobile.ui.Navigator
import id.lestari.mobile.ui.Screen
import id.lestari.mobile.ui.common.AmountRow
import id.lestari.mobile.ui.common.LestariIcons
import id.lestari.mobile.ui.common.LocalContainer
import id.lestari.mobile.ui.common.Page
import id.lestari.mobile.ui.common.Panel
import id.lestari.mobile.ui.common.form
import java.time.LocalDate
import kotlin.math.abs
import org.json.JSONObject

/** How a day went: what was sold, when, and what is running out. */
@Composable
fun DashboardRoute(navigator: Navigator, screen: Screen) {
    var day by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    val container = LocalContainer.current
    val model = viewModel(key = "dashboard-" + screen.key + day) { RecordModel(container.manage, "/dashboard?date=$day") }
    Page(stringResource(R.string.m_summary), navigator::back) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
            Column(Modifier.form(), Arrangement.spacedBy(12.dp)) {
                DateField(stringResource(R.string.m_date), day) { day = it }
                val error = model.error
                val data = model.record
                if (error != null) Failure(error, onRetry = model::load) else if (data == null) LinearProgressIndicator(Modifier.fillMaxWidth()) else Dashboard(data)
            }
        }
    }
}

@Composable
private fun Dashboard(data: JSONObject) {
    val summary = data.obj("summary")
    val compared = summary.obj("compared_to_previous")
    StatCard(stringResource(R.string.m_transactions), number(summary.optDouble("transaction_count", 0.0)), compared.at("transaction_count") as? Number)
    StatCard(stringResource(R.string.m_profit), rupiah(summary.optDouble("profit", 0.0)), compared.at("profit") as? Number)
    StatCard(stringResource(R.string.m_revenue), rupiah(summary.optDouble("revenue", 0.0)), compared.at("revenue") as? Number)
    val hours = data.optJSONArray("hourly").map { it }
    if (hours.isNotEmpty()) {
        var shown by rememberSaveable { mutableIntStateOf(0) }
        val kinds = listOf("transaction_count" to R.string.m_transactions, "revenue" to R.string.m_revenue, "profit" to R.string.m_profit)
        Panel {
            Text(stringResource(R.string.m_sales_per_hour), style = MaterialTheme.typography.titleSmall)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                kinds.forEachIndexed { i, (_, name) -> SegmentedButton(shown == i, { shown = i }, SegmentedButtonDefaults.itemShape(i, kinds.size), icon = {}) { Text(stringResource(name), maxLines = 1) } }
            }
            AreaChart(hours.map { it.optDouble(kinds[shown].first, 0.0) })
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                listOf("00", "06", "12", "18", "23").forEach { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
    val top = data.optJSONArray("top_products").map { it }
    Panel {
        Text(stringResource(R.string.m_top_products), style = MaterialTheme.typography.titleSmall)
        if (top.isEmpty()) Text(stringResource(R.string.m_no_sales_yet), color = MaterialTheme.colorScheme.onSurfaceVariant)
        top.forEach { AmountRow(number(it.optDouble("quantity", 0.0)) + " × " + it.optString("name"), rupiah(it.optDouble("revenue", 0.0))) }
    }
    val low = data.optJSONArray("low_stock").map { it }
    Panel {
        Text(stringResource(R.string.m_low_stock), style = MaterialTheme.typography.titleSmall)
        if (low.isEmpty()) Text(stringResource(R.string.m_all_stock_levels_are_fine), color = MaterialTheme.colorScheme.onSurfaceVariant)
        low.forEach { AmountRow(it.optString("name"), number(it.optDouble("stock", 0.0)), color = MaterialTheme.colorScheme.error) }
    }
}

/** A number that matters, and how it compares with the day before. */
@Composable
fun StatCard(label: String, value: String, change: Number? = null) = Surface(
    Modifier.fillMaxWidth(), MaterialTheme.shapes.medium, MaterialTheme.colorScheme.surfaceContainerLow, shadowElevation = 1.dp,
) {
    Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(44.dp).fillMaxHeight().background(MaterialTheme.colorScheme.primary), Alignment.Center) { Icon(LestariIcons.Chart, null, tint = MaterialTheme.colorScheme.onPrimary) }
        Column(Modifier.weight(1f).padding(16.dp, 12.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        if (change != null) {
            val percent = change.toDouble()
            Text(
                stringResource(R.string.m_1_s_vs_the_day_before, (if (percent < 0) "-" else "+") + number(Math.round(abs(percent)).toDouble())), Modifier.width(112.dp).padding(end = 12.dp),
                color = if (percent < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}
