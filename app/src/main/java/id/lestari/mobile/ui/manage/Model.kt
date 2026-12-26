package id.lestari.mobile.ui.manage

import androidx.annotation.StringRes

/** What a field holds, which decides how it is shown and typed. PLAIN_NUMBER has no dots between the thousands, such as a year. CODE is a word of the server, see [CODES]. */
enum class Kind { TEXT, MULTILINE, EMAIL, PHONE, PASSWORD, NUMBER, PLAIN_NUMBER, MONEY, PERCENT, DATE, DATE_TIME, SWITCH, SELECT, MULTI_SELECT, IMAGE, COLOR, ITEMS, CODE, HEADING }

/** One of the values a field can have. [text] is for names that are the same in every language. */
class Choice(val value: Any, @param:StringRes val label: Int = 0, val text: String? = null)

/** Records to choose from: the field stores their id and shows [label]. */
class Lookup(val endpoint: String, val label: String = "name", val query: String = "")

/** An attribute of a record. [key] may go into an object: `category.name`. */
class Field(
    val key: String,
    @param:StringRes val label: Int,
    val kind: Kind = Kind.TEXT,
    val choices: List<Choice> = emptyList(),
    val lookup: Lookup? = null,
    val isRequired: Boolean = false,
    /** Not required when this list has rows. */
    val requiredUnless: String? = null,
    val default: Any? = null,
    val min: Double = 0.0,
    val max: Double? = null,
    @param:StringRes val help: Int? = null,
    /** Only shown when that field has one of these values. */
    val showIf: Pair<String, Set<String>>? = null,
    /** Hidden when this list has rows, which then have it instead. */
    val hideWith: String? = null,
    /** ITEMS: the attributes of a row. */
    val fields: List<Field> = emptyList(),
    /** ITEMS: rows are records with an id; an edit sends the id and what changed. */
    val keepsId: Boolean = false,
    /** An edit also sends the value the form showed as `<key>_shown`, and the server applies the difference. */
    val sendsShown: Boolean = false,
    val isReadOnly: Boolean = false,
    val isInForm: Boolean = true,
    val canScan: Boolean = false,
    /** HEADING: the fields under it are folded away at first. */
    val isClosed: Boolean = false,
)

fun heading(@StringRes label: Int, isClosed: Boolean = false) = Field("heading-$label", label, Kind.HEADING, isClosed = isClosed)

/**
 * Something to do with a record or a page besides saving it. `{key}` in [path] is filled in from the record.
 * [fileName]: the answer is a file. [opens]: it leads to another page, and [path] is the id of the record it is about.
 */
class Action(
    val id: String,
    @param:StringRes val label: Int,
    val method: String = "POST",
    val path: String = "",
    val form: List<Field> = emptyList(),
    /** Form fields that start with an attribute of the record. */
    val values: Map<String, String> = emptyMap(),
    @param:StringRes val confirm: Int? = null,
    val typeToConfirm: String? = null,
    @param:StringRes val success: Int? = null,
    val fileName: String? = null,
    val sendsPeriod: Boolean = false,
    val opens: String? = null,
    /** Offered when the attribute has this value. */
    val onlyIf: Pair<String, String?>? = null,
    val isDangerous: Boolean = false,
)

enum class Can { CREATE, READ, UPDATE, DELETE, IMPORT, EXPORT }

enum class Period { TODAY, WEEK, THIS_MONTH, LAST_MONTH, ALL, CUSTOM }

/** A list of the server and what can be done with its records. A report is one too, with a [period] and a [summary]. `{parent}` in [endpoint] is the record the list is about. */
class Resource(
    val id: String,
    @param:StringRes val title: Int,
    val endpoint: String,
    @param:StringRes val singular: Int = title,
    val idKey: String = "id",
    @param:StringRes val help: Int? = null,
    /** In the list: the name of a record, the number at its right, and what stands under the name. */
    val titleKey: String,
    val amountKey: String? = null,
    val lineKeys: List<String> = emptyList(),
    val imageKey: String? = null,
    val can: Set<Can> = emptySet(),
    @param:StringRes val searchHint: Int? = null,
    val sort: String = "",
    /** Null when the list has no dates. */
    val period: Period? = null,
    val filters: List<Field> = emptyList(),
    val summary: List<Field> = emptyList(),
    val columns: List<Field> = emptyList(),
    /** The keys of the names and the values of a bar chart. */
    val chart: Pair<String, String>? = null,
    val fields: List<Field> = emptyList(),
    val details: List<Field> = emptyList(),
    val detailPath: String? = null,
    val importModes: List<Choice> = emptyList(),
    /** A record that has this attribute can't be changed here. */
    val lockedBy: String? = null,
    val actions: List<Action> = emptyList(),
    val rowActions: List<Action> = emptyList(),
)

/** A page of settings: one record, saved as a whole. */
class SettingsPage(val id: String, @param:StringRes val title: Int, val endpoint: String, val fields: List<Field>, val actions: List<Action> = emptyList())
