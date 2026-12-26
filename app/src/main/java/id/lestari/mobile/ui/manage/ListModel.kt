package id.lestari.mobile.ui.manage

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.lestari.mobile.data.remote.ManageApi
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject

data class ListState(
    val rows: List<JSONObject> = emptyList(),
    val total: Int = 0,
    val summary: JSONObject? = null,
    val isLoading: Boolean = true,
    val error: IOException? = null,
    val text: String = "",
    val filters: Map<String, String> = emptyMap(),
    val period: Period? = null,
    val from: LocalDate? = null,
    val to: LocalDate? = null,
)

/** The first and last day of a period; null for all time. */
fun Period.days(today: LocalDate = LocalDate.now()): Pair<LocalDate, LocalDate>? = when (this) {
    Period.TODAY -> today to today
    Period.WEEK -> today.minusDays(6) to today
    Period.THIS_MONTH -> today.withDayOfMonth(1) to today
    Period.LAST_MONTH -> today.withDayOfMonth(1).minusMonths(1).let { it to it.plusMonths(1).minusDays(1) }
    Period.ALL, Period.CUSTOM -> null
}

/** A list of the server, page by page. It stays while a record is open on top of it, and reads again when something was saved. */
class ListModel(private val manage: ManageApi, private val resource: Resource, parent: String) : ViewModel() {
    private val endpoint = resource.endpoint.replace("{parent}", Uri.encode(parent))
    private val mutableState = MutableStateFlow(resource.period?.days().let { ListState(period = resource.period, from = it?.first, to = it?.second) })
    val state: StateFlow<ListState> = mutableState.asStateFlow()
    private var request: Job? = null

    init {
        load()
        viewModelScope.launch { manage.changes.drop(1).collect { load(isQuiet = true) } }
    }

    fun search(text: String) {
        mutableState.update { it.copy(text = text) }
        load(wait = 300)
    }

    fun filter(key: String, value: String) {
        mutableState.update { it.copy(filters = if (value.isEmpty()) it.filters - key else it.filters + (key to value)) }
        load()
    }

    fun show(period: Period, from: LocalDate? = null, to: LocalDate? = null) {
        val days = if (period == Period.CUSTOM) from to to else period.days()
        mutableState.update { it.copy(period = period, from = days?.first, to = days?.second) }
        load()
    }

    /** The search, filters and dates, for the list and its export. */
    fun query(): String = state.value.let { state ->
        buildList {
            if (state.text.isNotBlank()) add("q=" + Uri.encode(state.text.trim()))
            state.filters.forEach { (key, value) -> add(key + "=" + Uri.encode(value)) }
            state.from?.let { add("start_date=$it") }
            state.to?.let { add("end_date=$it") }
            if (resource.sort.isNotEmpty()) add(resource.sort)
        }.joinToString("&")
    }

    fun export(format: String): String = "$endpoint/export?format=$format&" + query()

    fun loadMore() {
        val state = state.value
        if (request?.isActive == true || state.isLoading || state.error != null || state.rows.size >= state.total) return
        read(state.rows.size / PAGE + 1, PAGE, 0) { state.rows + it }
    }

    /** [isQuiet]: as many rows as there are now, without showing that it is busy. */
    fun load(isQuiet: Boolean = false, wait: Long = 0) {
        request?.cancel()
        val size = if (isQuiet) (state.value.rows.size + PAGE - 1) / PAGE * PAGE else PAGE
        if (!isQuiet) mutableState.update { it.copy(isLoading = true, error = null) }
        read(1, size.coerceIn(PAGE, 1000), wait) { it }
    }

    private fun read(page: Int, size: Int, wait: Long, merge: (List<JSONObject>) -> List<JSONObject>) {
        request = viewModelScope.launch {
            delay(wait)
            try {
                val answer = manage.rows("$endpoint?page=$page&per_page=$size&" + query())
                mutableState.update { it.copy(rows = merge(answer.rows).distinctBy(::keyOf), total = answer.total, summary = answer.summary, isLoading = false, error = null) }
            } catch (e: IOException) {
                mutableState.update { it.copy(isLoading = false, error = e) }
            }
        }
    }

    /** Rows of a report have no id: then the whole row tells them apart. */
    fun keyOf(row: JSONObject): String = row.at(resource.idKey)?.toString() ?: row.toString()

    private companion object {
        const val PAGE = 50
    }
}
