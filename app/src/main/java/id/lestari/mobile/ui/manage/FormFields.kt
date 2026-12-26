package id.lestari.mobile.ui.manage

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import id.lestari.mobile.R
import id.lestari.mobile.data.remote.Rows
import id.lestari.mobile.ui.common.LestariIcons
import id.lestari.mobile.ui.common.LocalContainer
import id.lestari.mobile.ui.common.Panel
import id.lestari.mobile.ui.common.ThousandsTransformation
import id.lestari.mobile.ui.common.date
import id.lestari.mobile.ui.common.scanBarcode
import id.lestari.mobile.ui.sell.rememberSay
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** The fields of a form in panels, one for each heading. */
@Composable
fun FormPanels(form: FormState) {
    val groups = remember(form) {
        buildList<Pair<Field?, MutableList<Field>>> {
            form.fields.forEach { field -> if (field.kind == Kind.HEADING) add(field to mutableListOf()) else (lastOrNull() ?: (null to mutableListOf<Field>()).also(::add)).second.add(field) }
        }
    }
    groups.forEach { (heading, fields) ->
        // what the server refused must be seen
        var isOpen by rememberSaveable(heading?.key) { mutableStateOf(heading?.isClosed != true) }
        val hasError = fields.any { it.key in form.errors }
        Panel {
            if (heading != null) {
                Row(
                    Modifier.fillMaxWidth().then(if (heading.isClosed) Modifier.clickable { isOpen = !isOpen }.heightIn(min = 40.dp) else Modifier), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(heading.label), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    if (heading.isClosed) Icon(if (isOpen) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, null)
                }
            }
            if (isOpen || hasError) FieldInputs(fields.filter(form::isVisible), form)
        }
    }
}

/** Numbers that follow each other share a line. */
@Composable
private fun FieldInputs(fields: List<Field>, form: FormState) {
    var i = 0
    while (i < fields.size) {
        val field = fields[i]
        val next = fields.getOrNull(i + 1)
        if (field.isShort && next?.isShort == true) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { FieldInput(field, form) }
                Box(Modifier.weight(1f)) { FieldInput(next, form) }
            }
            i += 2
        } else {
            FieldInput(field, form)
            i++
        }
    }
}

private val Field.isShort: Boolean get() = kind == Kind.NUMBER || kind == Kind.MONEY || kind == Kind.PERCENT || kind == Kind.PLAIN_NUMBER

@Composable
fun FieldInput(field: Field, form: FormState) {
    val error = form.errors[field.key]
    val label = stringResource(field.label) + if (field.isRequired && !field.isReadOnly) " *" else ""
    when (field.kind) {
        Kind.SWITCH -> SwitchRow(label, form.isOn(field.key), field.help?.let { stringResource(it) }) { form.set(field.key, it) }
        Kind.SELECT, Kind.CODE -> ChoiceField(field, label, form.text(field.key), error) { form.set(field.key, it) }
        Kind.MULTI_SELECT -> MultiChoiceField(field, label, form.chosen(field.key), error) { form.set(field.key, it) }
        Kind.DATE, Kind.DATE_TIME -> DateField(label, form.text(field.key), error, field.help) { form.set(field.key, it) }
        Kind.IMAGE -> PhotoField(field, label, form.text(field.key), error) { form.set(field.key, it) }
        Kind.COLOR -> ColorField(label, form.text(field.key)) { form.set(field.key, it) }
        Kind.ITEMS -> ItemsField(field, label, form, error)
        else -> TypedField(field, label, form.text(field.key), error) { form.set(field.key, it) }
    }
}

@Composable
private fun Supporting(error: String?, help: Int?): (@Composable () -> Unit)? {
    val text = error ?: help?.let { stringResource(it) } ?: return null
    return { Text(text) }
}

@Composable
private fun TypedField(field: Field, label: String, value: String, error: String?, onChange: (String) -> Unit) {
    val isNumber = field.kind in setOf(Kind.NUMBER, Kind.PLAIN_NUMBER, Kind.MONEY, Kind.PERCENT)
    val context = LocalContext.current
    val say = rememberSay()
    OutlinedTextField(
        value, { onChange(if (isNumber) FormState.cleanNumber(it, value, field.kind) else it) }, Modifier.fillMaxWidth(), enabled = !field.isReadOnly,
        label = { Text(label) },
        prefix = if (field.kind == Kind.MONEY) ({ Text("Rp ") }) else null,
        suffix = if (field.kind == Kind.PERCENT) ({ Text("%") }) else null,
        trailingIcon = if (field.canScan) ({ IconButton({ scanBarcode(context, onChange) { say(null) } }) { Icon(LestariIcons.Scan, stringResource(R.string.scan)) } }) else null,
        isError = error != null, supportingText = Supporting(error, field.help),
        singleLine = field.kind != Kind.MULTILINE, minLines = if (field.kind == Kind.MULTILINE) 2 else 1,
        visualTransformation = when (field.kind) {
            Kind.MONEY, Kind.NUMBER, Kind.PERCENT -> ThousandsTransformation
            Kind.PASSWORD -> PasswordVisualTransformation()
            else -> VisualTransformation.None
        },
        keyboardOptions = KeyboardOptions(
            capitalization = if (field.kind == Kind.TEXT && !field.canScan || field.kind == Kind.MULTILINE) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
            keyboardType = when (field.kind) {
                Kind.MONEY, Kind.NUMBER, Kind.PLAIN_NUMBER, Kind.PERCENT -> KeyboardType.Decimal
                Kind.EMAIL -> KeyboardType.Email
                Kind.PHONE -> KeyboardType.Phone
                Kind.PASSWORD -> KeyboardType.Password
                else -> KeyboardType.Text
            },
            imeAction = if (field.kind == Kind.MULTILINE) ImeAction.Default else ImeAction.Next,
        ),
    )
}

@Composable
fun SwitchRow(label: String, isOn: Boolean, help: String? = null, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(isOn, role = Role.Switch, onValueChange = onChange), Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) {
        Text(label)
        if (help != null) Text(help, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
    Switch(isOn, null)
}

/** A field that is tapped instead of typed in. */
@Composable
fun TapField(label: String, value: String, error: String?, help: Int?, icon: @Composable () -> Unit, onClick: () -> Unit) = Box {
    OutlinedTextField(
        value, {}, Modifier.fillMaxWidth(), enabled = false, readOnly = true, label = { Text(label) }, trailingIcon = icon, isError = error != null, supportingText = Supporting(error, help), singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            disabledTextColor = MaterialTheme.colorScheme.onSurface, disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant, disabledSupportingTextColor = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            disabledBorderColor = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
        ),
    )
    Box(Modifier.matchParentSize().clickable(role = Role.DropdownList, onClickLabel = label, onClick = onClick))
}

@Composable
fun choiceText(choice: Choice): String = choice.text ?: stringResource(choice.label)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceField(field: Field, label: String, value: String, error: String?, onChange: (String) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    if (field.lookup == null && field.choices.size in 1..4) {
        // few enough to see at once
        Column {
            Text(label, color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                field.choices.forEach { choice ->
                    val isChosen = choice.value.toString() == value
                    FilterChip(isChosen, { onChange(if (isChosen && !field.isRequired) "" else choice.value.toString()) }, { Text(choiceText(choice)) })
                }
            }
            val note = error ?: field.help?.let { stringResource(it) }
            if (note != null) Text(note, color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        return
    }
    val names = rememberNames(field)
    TapField(label, if (value.isEmpty()) "" else names?.find { it.first == value }?.second ?: "…", error, field.help, { Icon(Icons.Default.ArrowDropDown, null) }) { isOpen = true }
    if (isOpen) {
        ChoiceSheet(label, field, names, setOf(value), { isOpen = false }, if (field.isRequired) null else ({ isOpen = false; onChange("") })) { isOpen = false; onChange(it) }
    }
}

@Composable
private fun MultiChoiceField(field: Field, label: String, chosen: List<String>, error: String?, onChange: (List<String>) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val names = rememberNames(field)
    TapField(label, chosen.mapNotNull { id -> names?.find { it.first == id }?.second }.joinToString(", "), error, field.help, { Icon(Icons.Default.ArrowDropDown, null) }) { isOpen = true }
    if (isOpen) ChoiceSheet(label, field, names, chosen.toSet(), { isOpen = false }, null) { onChange(if (it in chosen) chosen - it else chosen + it) }
}

/** The values of a field with their names; null until they are here. */
@Composable
internal fun rememberNames(field: Field): List<Pair<String, String>>? {
    val lookup = field.lookup ?: return field.choices.map { it.value.toString() to choiceText(it) }
    val manage = LocalContainer.current.manage
    val names by produceState<List<Pair<String, String>>?>(null, lookup.endpoint) {
        value = try {
            manage.lookup(lookup.endpoint + "?per_page=1000" + (if (lookup.query.isEmpty()) "" else "&" + lookup.query)).map { it.at("id").toString() to it.at(lookup.label)?.toString().orEmpty() }
        } catch (_: IOException) {
            emptyList()
        }
    }
    return names
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChoiceSheet(label: String, field: Field, names: List<Pair<String, String>>?, chosen: Set<String>, onDismiss: () -> Unit, onClear: (() -> Unit)?, onChoose: (String) -> Unit) = ModalBottomSheet(onDismiss) {
    var text by rememberSaveable { mutableStateOf("") }
    Column(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.titleMedium)
        if (field.lookup != null && (names?.size ?: 0) > 8) {
            OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), placeholder = { Text(stringResource(R.string.m_search)) }, singleLine = true)
        }
        if (names == null) CircularProgressIndicator(Modifier.padding(16.dp))
        LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).padding(bottom = 16.dp)) {
            if (onClear != null && text.isEmpty()) item { ChoiceRow(stringResource(R.string.m_none), false, onClear) }
            items(names.orEmpty().filter { it.second.contains(text.trim(), ignoreCase = true) }, { it.first }) { (id, name) -> ChoiceRow(name, id in chosen) { onChoose(id) } }
        }
    }
}

@Composable
private fun ChoiceRow(name: String, isChosen: Boolean, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 48.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Text(name, Modifier.weight(1f))
    if (isChosen) Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, value: String, error: String? = null, help: Int? = null, onChange: (String) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val day = runCatching { LocalDate.parse(value.take(10)) }.getOrNull()
    TapField(label, day?.let { date(it) }.orEmpty(), error, help, { Icon(Icons.Default.DateRange, null) }) { isOpen = true }
    if (isOpen) {
        val state = rememberDatePickerState((day ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            { isOpen = false },
            confirmButton = {
                TextButton({
                    isOpen = false
                    state.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()) }
                }) { Text(stringResource(R.string.m_choose)) }
            },
            dismissButton = { TextButton({ isOpen = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state) }
    }
}

@Composable
private fun PhotoField(field: Field, label: String, url: String, error: String?, onChange: (String) -> Unit) {
    val context = LocalContext.current
    val manage = LocalContainer.current.manage
    val messenger = rememberMessenger()
    var isSending by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            isSending = true
            messenger.attempt({ isSending = false }) { onChange(manage.upload("/uploads", readPhoto(context, uri), mapOf("purpose" to field.key)).getString("url")) }
        }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Picture(url, label, Modifier.size(72.dp))
        Column {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton({ picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, enabled = !isSending) { Text(stringResource(R.string.m_choose_a_photo)) }
                if (isSending) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                if (url.isNotEmpty() && !isSending) IconButton({ onChange("") }) { Icon(Icons.Default.Delete, stringResource(R.string.m_remove_photo)) }
            }
            if (error != null) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private val COLORS = listOf("#0f9d76", "#2563eb", "#7c3aed", "#db2777", "#dc2626", "#ea580c", "#ca8a04", "#65a30d", "#0891b2", "#475569")

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorField(label: String, value: String, onChange: (String) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        (COLORS + listOf(value).filter { it.isNotEmpty() && it !in COLORS }).forEach { code ->
            val color = runCatching { Color(code.toColorInt()) }.getOrNull() ?: return@forEach
            Box(Modifier.size(40.dp).clip(CircleShape).background(color).clickable(onClickLabel = code) { onChange(code) }, Alignment.Center) {
                if (code == value) Icon(Icons.Default.Check, null, tint = Color.White)
            }
        }
    }
}

@Composable
private fun ItemsField(field: Field, label: String, form: FormState, error: String?) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(label, style = MaterialTheme.typography.titleSmall)
    val note = error ?: field.help?.let { stringResource(it) }
    if (note != null) Text(note, color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    form.rowsOf(field.key).forEachIndexed { i, row ->
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(12.dp), Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val name = field.fields.first()
                Text(if (name.kind == Kind.TEXT) row.text(name.key).ifEmpty { "$label ${i + 1}" } else "${i + 1}", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                IconButton({ form.removeRow(field, row) }) { Icon(Icons.Default.Delete, stringResource(R.string.remove)) }
            }
            FieldInputs(field.fields.filter(row::isVisible), row)
        }
        HorizontalDivider(color = Color.Transparent)
    }
    OutlinedButton({ form.addRow(field) }) {
        Icon(Icons.Default.Add, null)
        Text(stringResource(R.string.m_add_row) + ": " + stringResource(field.label), Modifier.padding(start = 8.dp))
    }
}
