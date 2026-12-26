package id.lestari.mobile.data.local

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import id.lestari.mobile.data.model.CashDrawer
import id.lestari.mobile.data.model.Denominations
import id.lestari.mobile.data.model.Expense
import id.lestari.mobile.data.model.Shift
import id.lestari.mobile.data.model.SyncState
import id.lestari.mobile.data.model.total
import id.lestari.mobile.domain.newId
import java.time.Instant
import org.json.JSONObject

/** The cashier shifts of this phone; at most one is open. */
class ShiftStore(private val database: Database) {

    fun open(): Shift? = shifts("WHERE closed_at IS NULL").firstOrNull()

    fun recent(limit: Int): List<Shift> = shifts("WHERE closed_at IS NOT NULL ORDER BY opened_at DESC LIMIT ?", limit)

    fun byId(id: String): Shift? = shifts("WHERE id = ?", id).firstOrNull()

    /** The unsent shifts with the revision that is read: [Database] marks only that one as sent. */
    fun unsent(): List<Pair<Shift, Long>> = database.readableDatabase.let { db ->
        db.list("SELECT * FROM shifts WHERE sync_state <> 1 ORDER BY opened_at") { shift(db) to long("revision") }
    }

    fun start(drawer: CashDrawer, denominations: Denominations, at: Instant): String = newId().also { id ->
        database.write {
            insertOrThrow(
                "shifts", null,
                values(
                    "id" to id, "cash_drawer_id" to drawer.id, "cash_drawer_name" to drawer.name, "opened_at" to at.toEpochMilli(),
                    "opening_cash" to denominations.total(), "opening_denominations" to encode(denominations),
                ),
            )
        }
    }

    fun addExpense(shiftId: String, amount: Double, description: String, at: Instant) = database.write {
        insertOrThrow("expenses", null, values("id" to newId(), "shift_id" to shiftId, "created_at" to at.toEpochMilli(), "amount" to amount, "description" to description))
        touch(shiftId)
    }

    fun deleteExpense(shiftId: String, expenseId: String) = database.write {
        delete("expenses", "id = ? AND shift_id = ?", arrayOf(expenseId, shiftId))
        touch(shiftId)
    }

    private fun SQLiteDatabase.touch(shiftId: String) {
        execSQL("UPDATE shifts SET sync_state = 0, revision = revision + 1 WHERE id = ?", arrayOf(shiftId))
    }

    fun close(shift: Shift, denominations: Denominations, reason: String, at: Instant) = database.write {
        execSQL(
            """UPDATE shifts SET closed_at = ?, expected_cash = ?, actual_cash = ?, closing_denominations = ?, difference_reason = ?, sync_state = 0, revision = revision + 1
            WHERE id = ? AND closed_at IS NULL""",
            arrayOf<Any>(at.toEpochMilli(), shift.expectedCash, denominations.total(), encode(denominations), reason, shift.id),
        )
    }

    private fun shifts(condition: String, vararg args: Any?): List<Shift> =
        database.readableDatabase.let { db -> db.list("SELECT * FROM shifts $condition", *args) { shift(db) } }

    private fun Cursor.shift(db: SQLiteDatabase): Shift {
        val id = text("id")
        val sums = checkNotNull(
            db.first(
                """SELECT COALESCE(SUM(CASE WHEN payment_method = 'cash' THEN grand_total END), 0), COUNT(*), COALESCE(SUM(grand_total), 0)
                    , (SELECT COALESCE(SUM(refund_amount), 0) FROM returns WHERE shift_id = ?1 AND refund_method = 'cash')
                FROM sales WHERE shift_id = ?1""", id,
            ) { listOf(getDouble(0), getDouble(1), getDouble(2), getDouble(3)) },
        )
        return Shift(
            id = id,
            cashDrawerId = text("cash_drawer_id"),
            cashDrawerName = text("cash_drawer_name"),
            openedAt = Instant.ofEpochMilli(long("opened_at")),
            openingCash = double("opening_cash"),
            openingDenominations = decode(text("opening_denominations")),
            expenses = db.list("SELECT * FROM expenses WHERE shift_id = ? ORDER BY created_at, id", id) {
                Expense(text("id"), Instant.ofEpochMilli(long("created_at")), double("amount"), text("description"))
            },
            cashSales = sums[0],
            salesCount = sums[1].toInt(),
            salesTotal = sums[2],
            cashRefunds = sums[3],
            closedAt = longOrNull("closed_at")?.let(Instant::ofEpochMilli),
            expectedAtClosing = double("expected_cash"),
            actualCash = double("actual_cash"),
            closingDenominations = decode(text("closing_denominations")),
            differenceReason = text("difference_reason"),
            syncState = SyncState.entries[long("sync_state").toInt()],
            syncMessage = textOrNull("sync_message"),
        )
    }

    private fun encode(denominations: Denominations): String =
        JSONObject().apply { denominations.filterValues { it > 0 }.forEach { (value, count) -> put(value.toString(), count) } }.toString()

    private fun decode(json: String): Denominations = JSONObject(json).let { o -> o.keys().asSequence().associate { it.toLong() to o.getLong(it) } }
}
