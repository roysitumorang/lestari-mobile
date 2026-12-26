package id.lestari.mobile.data.local

import id.lestari.mobile.data.model.SyncState
import java.time.Instant
import java.time.temporal.ChronoUnit
import org.json.JSONObject

/** How many records wait to be sent, and how many of them the server refused. */
data class Unsent(val shifts: Int, val sales: Int, val returns: Int, val failed: Int) {
    val total: Int get() = shifts + sales + returns
}

/** Stores what a sync brings: the answers to the records sent, and the products and settings downloaded. */
class SyncStore(private val database: Database) {

    fun unsent(): Unsent = checkNotNull(
        database.readableDatabase.first(
            """SELECT (SELECT COUNT(*) FROM shifts WHERE sync_state <> 1), (SELECT COUNT(*) FROM sales WHERE sync_state <> 1), (SELECT COUNT(*) FROM returns WHERE sync_state <> 1)
                , (SELECT COUNT(*) FROM shifts WHERE sync_state = 2) + (SELECT COUNT(*) FROM sales WHERE sync_state = 2) + (SELECT COUNT(*) FROM returns WHERE sync_state = 2)""",
        ) { Unsent(getInt(0), getInt(1), getInt(2), getInt(3)) },
    )

    /** The messages of the refused records, each once. */
    fun failures(): List<String> = database.readableDatabase.list(
        """SELECT DISTINCT label || COALESCE(sync_message, '') FROM (
            SELECT '' AS label, sync_message, sync_state FROM shifts
            UNION ALL SELECT receipt_number || ': ', sync_message, sync_state FROM sales
            UNION ALL SELECT s.receipt_number || ': ', r.sync_message, r.sync_state FROM returns r JOIN sales s ON s.id = r.sale_id
        ) WHERE sync_state = 2 LIMIT 20""",
    ) { getString(0) }

    /** Stores the results of POST /sync. [revisions]: what was sent of each shift; one that changed since stays pending. */
    fun saveResults(results: JSONObject, revisions: Map<String, Long>) = database.write {
        val rows = results.getJSONArray("results")
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i)
            val id = row.getString("id")
            val isFailed = row.getString("status") == "failed"
            val state = (if (isFailed) SyncState.FAILED else SyncState.SENT).ordinal
            val message = if (isFailed) row.optString("message") else null
            when (row.getString("kind")) {
                "shift" -> update("shifts", values("sync_state" to state, "sync_message" to message), "id = ? AND revision = ?", arrayOf(id, revisions[id].toString()))
                "sale" -> update("sales", values("sync_state" to state, "sync_message" to message), "id = ?", arrayOf(id))
                "return" -> update("returns", values("sync_state" to state, "sync_message" to message), "id = ?", arrayOf(id))
            }
        }
    }

    /** Stores the data of GET /sync, all of it or nothing. */
    fun saveDownload(data: JSONObject, branchId: String, at: Instant) = database.write {
        val products = data.getJSONArray("products")
        if (data.getBoolean("is_full")) {
            delete("products", null, null)
        }
        for (i in 0 until products.length()) {
            saveProduct(products.getJSONObject(i))
        }
        data.optJSONArray("deleted_product_ids")?.let { ids -> for (i in 0 until ids.length()) delete("products", "id = ?", arrayOf(ids.getString(i))) }
        putMeta(MetaStore.LISTS, JSONObject().apply { MetaStore.LIST_KEYS.forEach { put(it, data.get(it)) } }.toString())
        putMeta(MetaStore.SYNCED_AT, data.getString("synced_at"))
        putMeta(MetaStore.LAST_SYNC, at.toEpochMilli().toString())
        putMeta(MetaStore.BRANCH_ID, branchId)
        // the server keeps everything; the phone only what a customer may come back with
        val old = at.minus(KEEP_DAYS, ChronoUnit.DAYS).toEpochMilli()
        execSQL(
            """DELETE FROM sales WHERE sync_state = 1 AND created_at < ? AND NOT EXISTS (SELECT 1 FROM returns r WHERE r.sale_id = sales.id AND r.sync_state <> 1)""", arrayOf<Any>(old),
        )
        execSQL(
            """DELETE FROM shifts WHERE sync_state = 1 AND closed_at < ? AND NOT EXISTS (SELECT 1 FROM sales s WHERE s.shift_id = shifts.id)
                AND NOT EXISTS (SELECT 1 FROM returns r WHERE r.shift_id = shifts.id)""", arrayOf<Any>(old),
        )
    }

    /** Empties the phone for another account. Never call it while records are unsent. */
    fun clear() = database.write {
        listOf("returns", "sales", "shifts", "products", "meta").forEach { delete(it, null, null) }
    }

    private companion object {
        const val KEEP_DAYS = 90L
    }
}
