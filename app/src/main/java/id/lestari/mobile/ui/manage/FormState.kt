package id.lestari.mobile.ui.manage

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import java.math.BigDecimal
import java.util.Base64
import org.json.JSONArray
import org.json.JSONObject

/** A row of an ITEMS field, or the whole form: what is typed in [fields], next to the [original] record. */
class FormState(val fields: List<Field>, val original: JSONObject? = null, start: Map<String, Any?> = emptyMap()) {

    /** Text for what is typed or chosen, Boolean for a switch, a list of ids for MULTI_SELECT. */
    private val values = mutableStateMapOf<String, Any?>()
    private val rows = mutableMapOf<String, SnapshotStateList<FormState>>()

    /** What the server or [check] found wrong, by field. */
    val errors = mutableStateMapOf<String, String>()

    var isTouched by mutableStateOf(false)
        private set

    val id: String? get() = original?.at("id")?.toString()

    init {
        fields.filter { it.kind != Kind.HEADING }.forEach { field ->
            val value = if (field.key in start) start[field.key] else if (original != null) original.at(field.key) else field.default
            when (field.kind) {
                Kind.ITEMS -> rows[field.key] = mutableStateListOf<FormState>().apply {
                    (value as? JSONArray)?.let { array -> repeat(array.length()) { add(FormState(field.fields, array.getJSONObject(it))) } }
                }
                Kind.SWITCH -> values[field.key] = value == true
                Kind.MULTI_SELECT -> values[field.key] = emptyList<String>()
                else -> values[field.key] = asText(value)
            }
        }
    }

    fun text(key: String): String = values[key] as? String ?: ""

    fun isOn(key: String): Boolean = values[key] == true

    @Suppress("UNCHECKED_CAST")
    fun chosen(key: String): List<String> = values[key] as? List<String> ?: emptyList()

    fun rowsOf(key: String): List<FormState> = rows[key].orEmpty()

    fun set(key: String, value: Any?) {
        if (values[key] == value) return
        values[key] = value
        errors.remove(key)
        isTouched = true
    }

    fun addRow(field: Field) {
        rows.getValue(field.key).add(FormState(field.fields))
        errors.remove(field.key)
        isTouched = true
    }

    fun removeRow(field: Field, row: FormState) {
        rows.getValue(field.key).remove(row)
        errors.remove(field.key)
        isTouched = true
    }

    /** Whether anything was typed, also in a row. */
    val isChanged: Boolean get() = isTouched || rows.values.any { list -> list.any(FormState::isChanged) }

    fun isVisible(field: Field): Boolean {
        val condition = field.showIf
        return field.isInForm && (condition == null || text(condition.first) in condition.second) && (field.hideWith == null || rowsOf(field.hideWith).isEmpty())
    }

    /** Marks required fields that are empty, and numbers outside their limits. */
    fun check(required: String): Boolean {
        errors.clear()
        fields.filter { isVisible(it) && !it.isReadOnly }.forEach { field ->
            val isEmpty = when (field.kind) {
                Kind.HEADING, Kind.SWITCH -> false
                Kind.ITEMS -> rowsOf(field.key).isEmpty()
                Kind.MULTI_SELECT -> chosen(field.key).isEmpty()
                else -> text(field.key).isBlank()
            }
            if (isEmpty && field.isRequired && field.requiredUnless?.let { rowsOf(it).isEmpty() } != false) errors[field.key] = required
        }
        return errors.isEmpty()
    }

    /**
     * The body of a request. [isWhole]: every attribute; otherwise an edit sends only what changed, so a value that somebody
     * else changed meanwhile, or that has more decimals than shown, stays as it is.
     */
    fun toJson(isWhole: Boolean = false): JSONObject = JSONObject().also { body ->
        fields.filter { it.kind != Kind.HEADING && isVisible(it) && !it.isReadOnly }.forEach { field ->
            when (field.kind) {
                Kind.ITEMS -> {
                    val list = rowsOf(field.key)
                    val before = original?.optJSONArray(field.key)
                    val isSame = original != null && list.size == (before?.length() ?: 0) &&
                        list.withIndex().all { (i, row) -> !row.isChanged && row.original != null && row.original.toString() == before?.getJSONObject(i).toString() }
                    if (isWhole || !isSame && (original != null || list.isNotEmpty())) {
                        body.put(field.key, JSONArray(list.map { row -> row.toJson(isWhole = !field.keepsId).apply { if (field.keepsId && row.id != null) put("id", row.id) } }))
                    }
                }
                Kind.MULTI_SELECT -> if (chosen(field.key).isNotEmpty() || isWhole) body.put(field.key, JSONArray(chosen(field.key)))
                Kind.SWITCH -> if (isWhole || original == null || isOn(field.key) != (original.at(field.key) == true)) body.put(field.key, isOn(field.key))
                Kind.PASSWORD -> if (text(field.key).isNotEmpty()) body.put(field.key, Base64.getEncoder().encodeToString(text(field.key).toByteArray()))
                else -> {
                    val value = asJson(field)
                    val isSame = if (original == null) value == JSONObject.NULL else text(field.key) == asText(original.at(field.key))
                    if (isWhole || !isSame) {
                        body.put(field.key, value)
                        if (field.sendsShown && original != null) body.put(field.key + "_shown", original.at(field.key) ?: 0)
                    }
                }
            }
        }
    }

    private fun asJson(field: Field): Any {
        val text = text(field.key).trim()
        if (text.isEmpty()) return JSONObject.NULL
        return when (field.kind) {
            Kind.NUMBER, Kind.PLAIN_NUMBER, Kind.MONEY, Kind.PERCENT -> text.toDoubleOrNull()?.let { if (it % 1.0 == 0.0 && it in -1e15..1e15) it.toLong() else it } ?: text
            Kind.SELECT -> field.choices.find { it.value.toString() == text }?.value ?: text
            else -> text
        }
    }

    companion object {
        internal fun asText(value: Any?): String = when (value) {
            null, JSONObject.NULL -> ""
            is Number -> BigDecimal(value.toString()).stripTrailingZeros().toPlainString()
            else -> value.toString()
        }

        /** Keeps a typed number to digits and one decimal point. In an amount of money a typed dot stands between thousands. */
        internal fun cleanNumber(typed: String, before: String, kind: Kind): String {
            var text = typed
            if (kind == Kind.MONEY || kind == Kind.NUMBER) {
                val isPointTyped = kind == Kind.NUMBER && typed.length == before.length + 1
                if ('.' in before) text = text.replace(",", "") else if (!isPointTyped || ',' in text) text = text.replace(".", "")
            }
            text = text.replace(',', '.').filter { it.isDigit() || it == '.' || it == '-' }
            val sign = if (text.startsWith("-") && kind != Kind.MONEY && kind != Kind.PERCENT) "-" else ""
            text = text.replace("-", "")
            val whole = text.substringBefore('.').trimStart('0').ifEmpty { if (text.isEmpty()) "" else "0" }
            val decimals = if ('.' in text) "." + text.substringAfter('.').replace(".", "").take(if (kind == Kind.PLAIN_NUMBER) 7 else 3) else ""
            return sign + whole.take(13) + decimals
        }
    }
}
