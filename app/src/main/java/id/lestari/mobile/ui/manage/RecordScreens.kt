package id.lestari.mobile.ui.manage

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import id.lestari.mobile.R
import id.lestari.mobile.data.local.map
import id.lestari.mobile.data.remote.ApiException
import id.lestari.mobile.data.remote.ManageApi
import id.lestari.mobile.ui.Navigator
import id.lestari.mobile.ui.Screen
import id.lestari.mobile.ui.common.AmountRow
import id.lestari.mobile.ui.common.BigButton
import id.lestari.mobile.ui.common.LocalContainer
import id.lestari.mobile.ui.common.Page
import id.lestari.mobile.ui.common.Panel
import id.lestari.mobile.ui.common.form
import java.io.IOException
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import org.json.JSONObject

/** One record of the server. */
class RecordModel(private val manage: ManageApi, private val path: String) : ViewModel() {
    var record by mutableStateOf<JSONObject?>(null)
        private set
    var error by mutableStateOf<IOException?>(null)
        private set

    init {
        load()
        viewModelScope.launch { manage.changes.drop(1).collect { if (record != null) load() } }
    }

    fun load() {
        error = null
        viewModelScope.launch {
            try {
                record = manage.get(path)
            } catch (e: IOException) {
                if (record == null) error = e
            }
        }
    }
}

/** What is typed in a form. It outlives a turn of the phone. [path] is null for a new record. */
class FormModel(private val manage: ManageApi, private val fields: List<Field>, private val path: String?) : ViewModel() {
    var form by mutableStateOf(if (path == null) FormState(fields) else null)
        private set
    var error by mutableStateOf<IOException?>(null)
        private set
    var isSaving by mutableStateOf(false)

    init {
        if (path != null) load()
    }

    fun load() {
        error = null
        viewModelScope.launch {
            try {
                form = FormState(fields, manage.get(path!!))
            } catch (e: IOException) {
                error = e
            }
        }
    }
}

/** A record to read, and what can be done with it. The id of the screen is the resource and the path of the record. */
@Composable
fun DetailRoute(navigator: Navigator, screen: Screen) {
    val resource = Resources.all.getValue(screen.id.substringBefore('/'))
    val path = "/" + screen.id.substringAfter('/')
    val container = LocalContainer.current
    val model = viewModel(key = "detail-" + screen.key) { RecordModel(container.manage, path) }
    val runner = rememberActionRunner(navigator)
    val messenger = rememberMessenger()
    var isDeleting by remember { mutableStateOf(false) }
    val record = model.record
    Page(stringResource(resource.singular), navigator::back) { padding ->
        val error = model.error
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
            if (error != null) Failure(error, onRetry = model::load) else if (record == null) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (record != null) {
                Column(Modifier.form(), Arrangement.spacedBy(12.dp)) {
                    Details(resource.details, record)
                    resource.rowActions.filter { it.fits(record) }.forEach { action -> OutlinedButton({ runner.start(action, record) }, Modifier.fillMaxWidth()) { Text(stringResource(action.label)) } }
                    if (Can.DELETE in resource.can) {
                        OutlinedButton({ isDeleting = true }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.m_delete), color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
    runner.Dialogs()
    if (isDeleting && record != null) {
        ConfirmAction(stringResource(R.string.m_delete), stringResource(R.string.m_delete_1_s_this_cannot_be_undone, record.at(resource.titleKey)?.toString().orEmpty()), null, { isDeleting = false }) {
            isDeleting = false
            messenger.attempt {
                container.manage.write("DELETE", path)
                navigator.close(screen)
                messenger.say(R.string.m_deleted)
            }
        }
    }
}

/** Parts of a sale that most sales don't have. */
private val EXTRAS = setOf("discount_total", "discount_amount", "tax_total", "service_charge", "fee_total", "rounding", "change_amount")

@Composable
private fun Details(fields: List<Field>, record: JSONObject) {
    val plain = fields.filter { it.kind != Kind.ITEMS && !(it.key in EXTRAS && (record.at(it.key) as? Number)?.toDouble() == 0.0) }.mapNotNull { field -> valueText(field, record)?.let { field to it } }
    val lists = fields.filter { it.kind == Kind.ITEMS }
    Panel { plain.forEachIndexed { i, (field, text) -> AmountRow(stringResource(field.label), text, isStrong = i == 0) } }
    lists.forEach { field ->
        val rows = record.optJSONArray(field.key).map { it }
        if (rows.isNotEmpty()) {
            Panel {
                Text(stringResource(field.label), style = MaterialTheme.typography.titleSmall)
                rows.forEachIndexed { i, row ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val texts = field.fields.filter { !(it.key in EXTRAS && (row.at(it.key) as? Number)?.toDouble() == 0.0) }.mapNotNull { sub -> valueText(sub, row)?.let { sub to it } }
                    // the first is its name and the last what it comes to
                    val last = texts.lastOrNull()?.takeIf { it.first.kind == Kind.MONEY || it.first.kind == Kind.NUMBER }
                    if (texts.isNotEmpty()) AmountRow(texts.first().second, last?.takeIf { it != texts.first() }?.second.orEmpty())
                    val middle = texts.drop(1).filter { it != last }.map { (sub, text) -> if (sub.kind == Kind.MONEY || sub.kind == Kind.NUMBER) stringResource(sub.label) + " " + text else text }
                    if (middle.isNotEmpty()) Text(middle.joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/** Adds or changes a record. The id of the screen is the resource, a slash, and the id of the record when there is one. */
@Composable
fun FormRoute(navigator: Navigator, screen: Screen) {
    val resource = Resources.all.getValue(screen.id.substringBefore('/'))
    val id = screen.id.substringAfter('/')
    val path = resource.endpoint + "/" + id
    val container = LocalContainer.current
    val model = viewModel(key = "form-" + screen.key) { FormModel(container.manage, resource.fields, path.takeIf { id.isNotEmpty() }) }
    val runner = rememberActionRunner(navigator)
    val messenger = rememberMessenger()
    var isDeleting by remember { mutableStateOf(false) }
    val record = model.form?.original
    val title = stringResource(if (id.isEmpty()) R.string.m_add else R.string.m_edit) + " " + stringResource(resource.singular).replaceFirstChar(Char::lowercase)
    FormPage(
        title, model, navigator, screen,
        actions = {
            if (record != null) {
                RecordMenu(resource.rowActions.filter { it.fits(record) }, Can.DELETE in resource.can, { runner.start(it, record) }) { isDeleting = true }
            }
        },
    ) { form ->
        val body = form.toJson()
        if (id.isEmpty()) container.manage.write("POST", resource.endpoint, body) else if (body.length() > 0) container.manage.write("PUT", path, body)
        navigator.close(screen)
    }
    runner.Dialogs()
    if (isDeleting && record != null) {
        ConfirmAction(stringResource(R.string.m_delete), stringResource(R.string.m_delete_1_s_this_cannot_be_undone, record.at(resource.titleKey)?.toString().orEmpty()), null, { isDeleting = false }) {
            isDeleting = false
            messenger.attempt {
                container.manage.write("DELETE", path)
                navigator.close(screen)
                messenger.say(R.string.m_deleted)
            }
        }
    }
}

@Composable
private fun RecordMenu(actions: List<Action>, canDelete: Boolean, onAction: (Action) -> Unit, onDelete: () -> Unit) {
    if (actions.isEmpty() && !canDelete) return
    var isOpen by remember { mutableStateOf(false) }
    IconButton({ isOpen = true }) { Icon(Icons.Default.MoreVert, stringResource(R.string.m_more)) }
    DropdownMenu(isOpen, { isOpen = false }) {
        actions.forEach { action -> DropdownMenuItem({ Text(stringResource(action.label)) }, { isOpen = false; onAction(action) }) }
        if (canDelete) DropdownMenuItem({ Text(stringResource(R.string.m_delete), color = MaterialTheme.colorScheme.error) }, { isOpen = false; onDelete() })
    }
}

@Composable
fun SettingsFormRoute(navigator: Navigator, screen: Screen) {
    val page = SettingsPages.all.getValue(screen.id)
    val container = LocalContainer.current
    val isReset = page === SettingsPages.RESET_DATA
    val model = viewModel(key = "settings-" + screen.key) { FormModel(container.manage, page.fields, page.endpoint.takeIf { !isReset }) }
    val runner = rememberActionRunner(navigator)
    var toConfirm by remember { mutableStateOf(false) }
    val messenger = rememberMessenger()
    val save: suspend (FormState) -> Unit = { form ->
        container.manage.write(if (isReset) "POST" else "PUT", page.endpoint, form.toJson(isWhole = true))
        navigator.close(screen)
        messenger.say(if (isReset) R.string.m_reset_started_you_will_be_notified_when else R.string.m_saved)
    }
    FormPage(
        stringResource(page.title), model, navigator, screen, extra = {
            page.actions.forEach { action ->
                OutlinedButton({ runner.start(action, null) }, Modifier.fillMaxWidth()) { Text(stringResource(action.label), color = if (action.isDangerous) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) }
            }
        },
        saveLabel = if (isReset) R.string.m_reset_data else R.string.m_save,
    ) { form -> if (isReset) toConfirm = true else save(form) }
    runner.Dialogs()
    val form = model.form
    if (toConfirm && form != null) {
        ConfirmAction(stringResource(R.string.m_reset_data), stringResource(R.string.m_deleted_data_cannot_be_recovered_download), "RESET", { toConfirm = false }) {
            toConfirm = false
            model.isSaving = true
            messenger.attempt({ model.isSaving = false }) { showErrors(form) { save(form) } }
        }
    }
}

/** Puts what the server refused under its fields. */
private suspend fun showErrors(form: FormState, block: suspend () -> Unit) = try {
    block()
} catch (e: ApiException) {
    form.errors.putAll(e.fields)
    throw e
}

@Composable
private fun FormPage(
    title: String, model: FormModel, navigator: Navigator, screen: Screen, actions: @Composable () -> Unit = {}, extra: @Composable () -> Unit = {}, saveLabel: Int = R.string.m_save, onSave: suspend (FormState) -> Unit,
) {
    val form = model.form
    val messenger = rememberMessenger()
    val required = stringResource(R.string.m_required)
    var isLeaving by remember { mutableStateOf(false) }
    val back = { if (form?.isChanged == true) isLeaving = true else navigator.close(screen) }
    BackHandler(onBack = back)
    Page(
        title, back, actions = actions,
        bottomBar = {
            if (form != null) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shadowElevation = 8.dp) {
                    BigButton(stringResource(saveLabel), Modifier.navigationBarsPadding().imePadding().padding(16.dp), enabled = !model.isSaving) {
                        if (form.check(required)) {
                            model.isSaving = true
                            messenger.attempt({ model.isSaving = false }) { showErrors(form) { onSave(form) } }
                        } else {
                            messenger.say(R.string.m_check_the_marked_fields)
                        }
                    }
                }
            }
        },
    ) { padding ->
        val scroll = rememberScrollState()
        LaunchedEffect(form) { if (form != null) scroll.scrollTo(0) }
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(scroll).padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
            val error = model.error
            if (error != null) Failure(error, onRetry = model::load) else if (form == null) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (form != null) {
                Column(Modifier.form(), Arrangement.spacedBy(12.dp)) {
                    FormPanels(form)
                    extra()
                }
            }
        }
    }
    if (isLeaving) ConfirmAction(stringResource(R.string.m_leave), stringResource(R.string.m_your_changes_will_be_lost), null, { isLeaving = false }) { isLeaving = false; navigator.close(screen) }
}
