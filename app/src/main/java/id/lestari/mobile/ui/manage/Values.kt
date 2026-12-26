package id.lestari.mobile.ui.manage

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import id.lestari.mobile.R
import id.lestari.mobile.domain.number
import id.lestari.mobile.domain.rupiah
import id.lestari.mobile.ui.common.date
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import org.json.JSONObject

/** An attribute of a record, null when it is missing or null. [path] may go into an object: `category.name`. */
internal fun JSONObject.at(path: String): Any? {
    val key = path.substringBefore('.')
    val value = opt(key)?.takeIf { it != JSONObject.NULL }
    return if (key == path) value else (value as? JSONObject)?.at(path.substringAfter('.'))
}

/** Fills `{key}` in from a record. */
internal fun String.fill(row: JSONObject): String = Regex("\\{([\\w.]+)\\}").replace(this) { Uri.encode(row.at(it.groupValues[1])?.toString().orEmpty()) }

/** An attribute as it is read, null when there is nothing to show. */
@Composable
fun valueText(field: Field, row: JSONObject): String? {
    val value = row.at(field.key) ?: return null
    return when (field.kind) {
        Kind.MONEY -> (value as? Number)?.let { rupiah(it.toDouble()) }
        Kind.NUMBER -> (value as? Number)?.let { number(it.toDouble()) }
        Kind.PERCENT -> (value as? Number)?.let { number(it.toDouble()) + "%" }
        Kind.SWITCH -> stringResource(if (value == true) R.string.m_yes else R.string.m_no)
        Kind.DATE -> day(value.toString())?.let { date(it) } ?: value.toString()
        Kind.DATE_TIME -> moment(value.toString())
        Kind.CODE, Kind.SELECT -> codeText(value.toString())
        // the one category the server names itself
        else -> if (field.key == "category" && value == "Shift expense") codeText("Shift expense") else value.toString().ifBlank { null }
    }
}

@Composable
fun codeText(code: String): String = CODES[code]?.let { stringResource(it) } ?: code.replace('_', ' ').replaceFirstChar(Char::uppercase)

private fun day(text: String): LocalDate? = try {
    LocalDate.parse(text.take(10))
} catch (_: DateTimeParseException) {
    null
}

@Composable
private fun moment(text: String): String {
    val at = remember(text) { runCatching { OffsetDateTime.parse(text) }.getOrNull() } ?: return text
    return DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", LocalConfiguration.current.locales[0]).format(at.atZoneSameInstant(ZoneId.systemDefault()))
}

/** What stands under the name of a record in a list. */
@Composable
fun lineText(resource: Resource, row: JSONObject): String = resource.lineKeys.mapNotNull { key ->
    val field = resource.columns.find { it.key == key } ?: return@mapNotNull null
    val value = valueText(field, row)
    when {
        value == null || value.isEmpty() -> null
        // a switch says something in one of its positions only
        field.kind == Kind.SWITCH && key == "is_active" -> if (row.at(key) == true) null else stringResource(R.string.m_inactive)
        field.kind == Kind.SWITCH -> if (row.at(key) == true) stringResource(field.label) else null
        field.kind == Kind.NUMBER || field.kind == Kind.MONEY -> stringResource(field.label) + " " + value
        else -> value
    }
}.joinToString(" · ")
