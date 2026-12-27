package id.lestari.mobile.ui.manage

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.lestari.mobile.R
import id.lestari.mobile.data.local.map
import id.lestari.mobile.ui.Navigator
import id.lestari.mobile.ui.Place
import id.lestari.mobile.ui.Screen
import id.lestari.mobile.ui.common.AmountRow
import id.lestari.mobile.ui.common.BigButton
import id.lestari.mobile.ui.common.EmptyState
import id.lestari.mobile.ui.common.LocalContainer
import id.lestari.mobile.ui.common.Page
import id.lestari.mobile.ui.common.Panel
import id.lestari.mobile.ui.common.date
import id.lestari.mobile.ui.common.scanBarcode
import id.lestari.mobile.ui.sell.SearchBox
import id.lestari.mobile.ui.sell.rememberSay
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.json.JSONObject

/** The id of a list screen is that of its resource, and after a slash the record it is about. */
@Composable
fun ListRoute(navigator: Navigator, screen: Screen) {
    val resource = Resources.all.getValue(screen.id.substringBefore('/'))
    val container = LocalContainer.current
    val model = viewModel(key = "list-" + screen.key) { ListModel(container.manage, resource, screen.id.substringAfter('/', "")) }
    val state by model.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val messenger = rememberMessenger()
    val say = rememberSay()
    val runner = rememberActionRunner(navigator)
    var sheet by remember { mutableStateOf<JSONObject?>(null) }
    var isImporting by remember { mutableStateOf(false) }
    val open = { row: JSONObject ->
        val id = row.at(resource.idKey)?.toString().orEmpty()
        when {
            Can.UPDATE in resource.can && resource.lockedBy?.let { row.at(it) } == null -> navigator.open(Place.Form, resource.id + "/" + id)
            resource.detailPath != null -> navigator.open(Place.Detail, resource.id + resource.detailPath.fill(row))
            Can.READ in resource.can && resource.details.isNotEmpty() -> navigator.open(Place.Detail, resource.id + resource.endpoint + "/" + id)
            else -> sheet = row
        }
    }
    Page(
        stringResource(resource.title), navigator::back,
        actions = {
            ListMenu(
                resource, { format -> messenger.attempt { runner.save(model.export(format), resource.id + "." + format) } }, { isImporting = true }, { runner.start(it, null, model.query()) },
            )
        },
        floating = {
            if (Can.CREATE in resource.can) {
                ExtendedFloatingActionButton({ Text(stringResource(R.string.m_add)) }, { Icon(Icons.Default.Add, null) }, { navigator.open(Place.Form, resource.id + "/") }, containerColor = MaterialTheme.colorScheme.primary)
            }
        },
    ) { padding ->
        val onScan = if (resource.id == "products" || resource.id == "stock") ({ scanBarcode(context, model::search) { say(null) } }) else null
        RecordList(resource, state, model, onScan, open, Modifier.padding(padding))
    }
    sheet?.let { row -> RowSheet(resource, row, { sheet = null }) { sheet = null; runner.start(it, row) } }
    if (isImporting) ImportSheet(resource, runner) { isImporting = false }
    runner.Dialogs()
}

@Composable
private fun RecordList(resource: Resource, state: ListState, model: ListModel, onScan: (() -> Unit)?, onOpen: (JSONObject) -> Unit, modifier: Modifier) =
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (resource.searchHint != null) item("search") { SearchBox(state.text, model::search, {}, onScan, Modifier.padding(horizontal = 16.dp), stringResource(resource.searchHint)) }
        if (resource.period != null || resource.filters.isNotEmpty()) item("filters") { FilterChips(resource, state, model) }
        val summary = state.summary
        if (summary != null && resource.summary.isNotEmpty()) {
            item("summary") {
                Column(Modifier.padding(16.dp, 8.dp), Arrangement.spacedBy(8.dp)) { resource.summary.forEach { StatCard(stringResource(it.label), valueText(it, summary).orEmpty()) } }
            }
        }
        val chart = resource.chart
        if (chart != null && state.rows.isNotEmpty()) {
            item("chart") {
                val values = state.rows.map { it.at(chart.first)?.toString().orEmpty() to ((it.at(chart.second) as? Number)?.toDouble() ?: 0.0) }
                Panel(Modifier.padding(16.dp, 4.dp)) { if (chart.first == "date") Bars(values.map { it.second }) else Donut(values, stringResource(R.string.m_more)) }
            }
        }
        if (state.isLoading) item("busy") { LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp)) }
        val error = state.error
        if (error != null) item("error") { Failure(error) { model.load() } }
        if (state.rows.isEmpty() && !state.isLoading && error == null) item("empty") { Box(Modifier.height(240.dp)) { EmptyState(stringResource(R.string.m_nothing_found)) } }
        items(state.rows, model::keyOf) { row ->
            RecordRow(resource, row, Modifier.clickable { onOpen(row) })
            HorizontalDivider(Modifier.padding(start = if (resource.imageKey == null) 16.dp else 76.dp), color = MaterialTheme.colorScheme.outlineVariant)
        }
        if (state.rows.size < state.total && error == null && !state.isLoading) {
            item("more") {
                LaunchedEffect(state.rows.size) { model.loadMore() }
                Box(Modifier.fillMaxWidth().padding(16.dp), Alignment.Center) { CircularProgressIndicator() }
            }
        }
    }

/** Why something from the server is not here, and a way to try again. */
@Composable
fun Failure(error: IOException, modifier: Modifier = Modifier, onRetry: () -> Unit) =
    Column(modifier.fillMaxWidth().padding(32.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        Text(LocalResources.current.reason(error), color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        OutlinedButton(onRetry) { Text(stringResource(R.string.m_try_again)) }
    }

@Composable
private fun ListMenu(resource: Resource, onExport: (String) -> Unit, onImport: () -> Unit, onAction: (Action) -> Unit) {
    if (resource.actions.isEmpty() && Can.EXPORT !in resource.can && Can.IMPORT !in resource.can) return
    var isOpen by remember { mutableStateOf(false) }

    @Composable
    fun Entry(text: Int, onClick: () -> Unit) = DropdownMenuItem({ Text(stringResource(text)) }, { isOpen = false; onClick() })
    IconButton({ isOpen = true }) { Icon(Icons.Default.MoreVert, stringResource(R.string.m_more)) }
    DropdownMenu(isOpen, { isOpen = false }) {
        if (Can.EXPORT in resource.can) {
            Entry(R.string.m_export_to_excel) { onExport("xlsx") }
            Entry(R.string.m_export_to_pdf) { onExport("pdf") }
        }
        if (Can.IMPORT in resource.can) Entry(R.string.m_import_from_a_file, onImport)
        resource.actions.forEach { Entry(it.label) { onAction(it) } }
    }
}

@Composable
fun RecordRow(resource: Resource, row: JSONObject, modifier: Modifier = Modifier) = Row(
    modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    val title = resource.columns.find { it.key == resource.titleKey }?.let { valueText(it, row) } ?: row.at(resource.titleKey)?.toString().orEmpty()
    if (resource.imageKey != null) Picture(row.at(resource.imageKey)?.toString().orEmpty(), title)
    Column(Modifier.weight(1f)) {
        val isNew = resource.id == "notifications" && row.at("read_at") == null
        Text(title.ifEmpty { "–" }, style = MaterialTheme.typography.bodyLarge, fontWeight = if (isNew) FontWeight.Bold else null, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val line = lineText(resource, row)
        if (line.isNotEmpty()) Text(line, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
        if (row.has("changes")) changeLines(row).forEach { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis) }
    }
    val amount = resource.columns.find { it.key == resource.amountKey }
    if (amount != null) {
        val isNegative = (row.at(amount.key) as? Number)?.toDouble()?.let { it < 0 } == true
        // a discount of 10 is 10% or Rp 10
        val isPercent = (row.at("type") ?: row.at("amount_type")) == "percent"
        val shown = if (resource.id == "discounts" || resource.id == "fees") Field(amount.key, amount.label, if (isPercent) Kind.PERCENT else Kind.MONEY) else amount
        Text(valueText(shown, row).orEmpty(), color = if (isNegative) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun FilterChips(resource: Resource, state: ListState, model: ListModel) = Column {
    if (state.period != null) PeriodChips(state, resource.period == Period.ALL, model::show)
    if (resource.filters.isNotEmpty()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp)) {
            resource.filters.forEach { field -> FilterMenu(field, state.filters[field.key].orEmpty()) { model.filter(field.key, it) } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeriodChips(state: ListState, hasAll: Boolean, onShow: (Period, LocalDate?, LocalDate?) -> Unit) {
    var isChoosing by remember { mutableStateOf(false) }
    val names = listOfNotNull(
        if (hasAll) Period.ALL to R.string.m_all_time else null, Period.TODAY to R.string.m_today, Period.WEEK to R.string.m_last_7_days, Period.THIS_MONTH to R.string.m_this_month,
        Period.LAST_MONTH to R.string.m_last_month, Period.CUSTOM to R.string.m_other_dates,
    )
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp)) {
        names.forEach { (period, name) ->
            val isChosen = state.period == period
            val text = if (isChosen && period == Period.CUSTOM && state.from != null && state.to != null) date(state.from) + " – " + date(state.to) else stringResource(name)
            FilterChip(isChosen, { if (period == Period.CUSTOM) isChoosing = true else onShow(period, null, null) }, { Text(text) })
        }
    }
    if (isChoosing) {
        val range = rememberDateRangePickerState()
        fun day(millis: Long?) = millis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
        DatePickerDialog(
            { isChoosing = false },
            confirmButton = {
                TextButton(
                    { isChoosing = false; onShow(Period.CUSTOM, day(range.selectedStartDateMillis), day(range.selectedEndDateMillis ?: range.selectedStartDateMillis)) }, enabled = range.selectedStartDateMillis != null,
                ) { Text(stringResource(R.string.m_choose)) }
            },
            dismissButton = { TextButton({ isChoosing = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DateRangePicker(range, Modifier.weight(1f)) }
    }
}

@Composable
private fun FilterMenu(field: Field, value: String, onChange: (String) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    val names = rememberNames(field)
    FilterChip(value.isNotEmpty(), { isOpen = true }, { Text(names?.find { it.first == value }?.second ?: stringResource(field.label)) }, trailingIcon = { Icon(Icons.Default.ArrowDropDown, null) })
    if (isOpen) ChoiceSheet(stringResource(field.label), field, names, setOf(value), { isOpen = false }, { isOpen = false; onChange("") }) { isOpen = false; onChange(it) }
}

/** A record that has no page of its own: all of its columns, and what can be done with it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RowSheet(resource: Resource, row: JSONObject, onDismiss: () -> Unit, onAction: (Action) -> Unit) = ModalBottomSheet(onDismiss) {
    Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp, 0.dp, 16.dp, 24.dp), Arrangement.spacedBy(8.dp)) {
        resource.columns.forEachIndexed { i, field -> valueText(field, row)?.let { AmountRow(stringResource(field.label), it, isStrong = i == 0) } }
        resource.rowActions.filter { it.fits(row) }.forEach { action -> OutlinedButton({ onAction(action) }, Modifier.fillMaxWidth()) { Text(stringResource(action.label)) } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImportSheet(resource: Resource, runner: ActionRunner, onDismiss: () -> Unit) = ModalBottomSheet(onDismiss) {
    val context = LocalContext.current
    val manage = LocalContainer.current.manage
    val messenger = rememberMessenger()
    var mode by remember { mutableStateOf(resource.importModes.firstOrNull()?.value?.toString().orEmpty()) }
    var isBusy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<JSONObject?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            isBusy = true
            messenger.attempt({ isBusy = false }) {
                result = manage.upload(resource.endpoint + "/import", readFile(context, uri), if (mode.isEmpty()) emptyMap() else mapOf("mode" to mode))
                manage.changed()
            }
        }
    }
    Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp, 0.dp, 16.dp, 24.dp), Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.m_import_from_a_file), style = MaterialTheme.typography.titleMedium)
        resource.importModes.forEach { FilterChip(it.value == mode, { mode = it.value.toString() }, { Text(choiceText(it)) }) }
        BigButton(stringResource(R.string.m_excel_or_csv_file), enabled = !isBusy) {
            picker.launch(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "text/csv", "text/comma-separated-values", "application/octet-stream"))
        }
        TextButton({ messenger.attempt { runner.save(resource.endpoint + "/import-template", resource.id + "-template.xlsx") } }) { Text(stringResource(R.string.m_import_template)) }
        if (isBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
        result?.let { done ->
            Text(stringResource(R.string.m_1_s_added_2_s_changed_3_s_failed, done.optInt("created").toString(), done.optInt("updated").toString(), done.optInt("failed").toString()))
            done.optJSONArray("errors").map { it }.take(20).forEach {
                Text(stringResource(R.string.m_row_1_s_2_s, it.at("row").toString(), it.at("message").toString()), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
