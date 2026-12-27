package id.lestari.mobile.ui.manage

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import id.lestari.mobile.R
import id.lestari.mobile.data.remote.ApiException
import id.lestari.mobile.data.remote.ManageApi
import id.lestari.mobile.ui.Navigator
import id.lestari.mobile.ui.Place
import id.lestari.mobile.ui.common.BigButton
import id.lestari.mobile.ui.common.LocalContainer
import org.json.JSONArray
import org.json.JSONObject

/** Whether an action makes sense for a record. */
fun Action.fits(row: JSONObject): Boolean = onlyIf == null || row.at(onlyIf.first)?.toString() == onlyIf.second

/** Runs the actions of a page: asks what an action needs to know, or whether it is really meant, and then sends it. */
class ActionRunner(private val navigator: Navigator, private val context: Context, private val manage: ManageApi, private val messenger: Messenger) {
    private class Started(val action: Action, val row: JSONObject, val query: String, val onDone: (JSONObject) -> Unit)

    private var asked by mutableStateOf<Started?>(null)
    private var isBusy by mutableStateOf(false)

    fun start(action: Action, row: JSONObject?, query: String = "", onDone: (JSONObject) -> Unit = {}) {
        val started = Started(action, row ?: JSONObject(), query, onDone)
        when {
            action.opens == "two-factor" -> navigator.open(Place.TwoFactor)
            action.opens != null -> navigator.open(Place.List, action.opens + "/" + action.path.fill(started.row))
            action.form.isNotEmpty() || action.confirm != null -> asked = started
            else -> run(started, null)
        }
    }

    suspend fun save(path: String, name: String) {
        saveAndOpen(context, manage.download(path, name))
        messenger.say(R.string.m_saved_in_downloads_1_s, name)
    }

    private fun run(started: Started, form: FormState?) {
        if (isBusy) return
        isBusy = true
        val action = started.action
        messenger.attempt({ isBusy = false }) {
            try {
                val path = action.path.fill(started.row)
                val body = form?.toJson() ?: JSONObject()
                if (action.fileName != null) {
                    save(path + "?" + (query(body) + started.query).trim('&'), action.fileName)
                } else {
                    if (action.sendsPeriod) Uri.parse("?" + started.query).let { uri -> listOf("start_date", "end_date").forEach { body.put(it, uri.getQueryParameter(it) ?: JSONObject.NULL) } }
                    val answer = manage.write(action.method, path, body)
                    messenger.say(action.success ?: R.string.m_done)
                    started.onDone(answer)
                }
                asked = null
            } catch (e: ApiException) {
                if (form == null || e.fields.isEmpty()) throw e
                form.errors.putAll(e.fields)
                // a message that belongs to no field shown is told instead
                if (e.fields.keys.none { key -> form.fields.any { it.key == key } }) throw e
            }
        }
    }

    private fun query(body: JSONObject): String = buildString {
        body.keys().forEach { key ->
            when (val value = body.get(key)) {
                is JSONArray -> repeat(value.length()) { append("$key[]=" + Uri.encode(value.getString(it)) + "&") }
                is Boolean -> append(key + "=" + (if (value) "1" else "0") + "&")
                JSONObject.NULL -> Unit
                else -> append(key + "=" + Uri.encode(value.toString()) + "&")
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun Dialogs() {
        val started = asked ?: return
        val action = started.action
        if (action.form.isEmpty()) {
            ConfirmAction(stringResource(action.label), stringResource(action.confirm!!), action.typeToConfirm, { asked = null }) { asked = null; run(started, null) }
            return
        }
        val form = remember(started) { FormState(action.form, start = action.values.mapValues { (_, key) -> started.row.at(key) }) }
        val required = stringResource(R.string.m_required)
        ModalBottomSheet({ asked = null }) {
            Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().imePadding().padding(16.dp, 0.dp, 16.dp, 24.dp), Arrangement.spacedBy(12.dp)) {
                Text(stringResource(action.label), style = MaterialTheme.typography.titleMedium)
                form.fields.filter(form::isVisible).forEach { FieldInput(it, form) }
                BigButton(stringResource(action.label), enabled = !isBusy) { if (form.check(required)) run(started, form) }
            }
        }
    }
}

/** Asks before something that can't be undone, some of it with a word to type. */
@Composable
fun ConfirmAction(title: String, text: String, word: String?, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    var typed by remember { mutableStateOf("") }
    AlertDialog(
        onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text)
                if (word != null) OutlinedTextField(typed, { typed = it }, label = { Text(stringResource(R.string.m_type_1_s_to_confirm, word)) }, singleLine = true)
            }
        },
        confirmButton = { TextButton(onConfirm, enabled = word == null || typed.trim() == word) { Text(title) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Asks why something is deleted: the reason stays with it in the activity log. */
@Composable
fun DeleteDialog(name: String, onDismiss: () -> Unit, onDelete: (reason: String) -> Unit) {
    var reason by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismiss,
        title = { Text(stringResource(R.string.m_delete)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.m_delete_1_s_this_cannot_be_undone, name))
                OutlinedTextField(reason, { reason = it.take(200) }, label = { Text(stringResource(R.string.m_reason)) }, singleLine = true)
            }
        },
        confirmButton = { TextButton({ onDelete(reason.trim()) }, enabled = reason.isNotBlank()) { Text(stringResource(R.string.m_delete), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun rememberActionRunner(navigator: Navigator): ActionRunner {
    val context = LocalContext.current
    val manage = LocalContainer.current.manage
    val messenger = rememberMessenger()
    return remember(navigator, manage, messenger) { ActionRunner(navigator, context, manage, messenger) }
}
