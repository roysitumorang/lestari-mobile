package id.lestari.mobile.data.local

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The SQLite database of the phone: what it downloaded to sell with, and what it recorded. Everything the cashier does is
 * written here first and sent later, so selling never waits for the network.
 *
 * Times are milliseconds since 1970. [changes] counts the writes, so screens know when to read again.
 */
class Database(context: Context, name: String? = "lestari.db") : SQLiteOpenHelper(context, name, null, VERSION) {

    private val mutableChanges = MutableStateFlow(0)
    val changes: StateFlow<Int> = mutableChanges.asStateFlow()

    init {
        setWriteAheadLoggingEnabled(true)
    }

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) = SCHEMA.forEach(db::execSQL)

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    /** Runs [block] in one transaction: all of it is stored, or nothing. */
    fun <T> write(block: SQLiteDatabase.() -> T): T {
        val db = writableDatabase
        db.beginTransaction()
        val result = try {
            db.block().also { db.setTransactionSuccessful() }
        } finally {
            db.endTransaction()
        }
        mutableChanges.update { it + 1 }
        return result
    }

    private companion object {
        const val VERSION = 1

        val SCHEMA = listOf(
            "CREATE TABLE meta (key TEXT NOT NULL PRIMARY KEY, value TEXT NOT NULL) WITHOUT ROWID",
            """CREATE TABLE products (
                row INTEGER NOT NULL PRIMARY KEY
                , id TEXT NOT NULL UNIQUE
                , parent_id TEXT
                , variant_name TEXT
                , has_variants INTEGER NOT NULL
                , name TEXT NOT NULL
                , item_type TEXT NOT NULL
                , sku TEXT NOT NULL
                , barcode TEXT
                , category_id TEXT
                , unit TEXT
                , selling_price REAL NOT NULL
                , price_type TEXT NOT NULL
                , discount_type TEXT
                , discount_value REAL
                , wholesale_prices TEXT NOT NULL
                , track_stock INTEGER NOT NULL
                , stock REAL NOT NULL
                , minimum_stock REAL
                , is_available INTEGER NOT NULL
            )""",
            "CREATE INDEX products_parent_id_idx ON products (parent_id)",
            "CREATE INDEX products_barcode_idx ON products (barcode)",
            "CREATE INDEX products_name_idx ON products (name COLLATE NOCASE)",
            // Full-text index of the products. It only holds the words: the texts are read from products (content=), which
            // the triggers keep in step. The prefix indexes make the first letters of a word fast.
            """CREATE VIRTUAL TABLE products_fts USING fts4(
                content="products", name, variant_name, sku, barcode, tokenize=unicode61 "remove_diacritics=1", prefix="1,2,3,4"
            )""",
            "CREATE TRIGGER products_fts_before_update BEFORE UPDATE OF name, variant_name, sku, barcode ON products BEGIN DELETE FROM products_fts WHERE docid = old.row; END",
            "CREATE TRIGGER products_fts_before_delete BEFORE DELETE ON products BEGIN DELETE FROM products_fts WHERE docid = old.row; END",
            "CREATE TRIGGER products_fts_after_update AFTER UPDATE OF name, variant_name, sku, barcode ON products BEGIN INSERT INTO products_fts (docid, name, variant_name, sku, barcode) VALUES (new.row, new.name, new.variant_name, new.sku, new.barcode); END",
            "CREATE TRIGGER products_fts_after_insert AFTER INSERT ON products BEGIN INSERT INTO products_fts (docid, name, variant_name, sku, barcode) VALUES (new.row, new.name, new.variant_name, new.sku, new.barcode); END",
            """CREATE TABLE shifts (
                id TEXT NOT NULL PRIMARY KEY
                , cash_drawer_id TEXT NOT NULL
                , cash_drawer_name TEXT NOT NULL
                , opened_at INTEGER NOT NULL
                , opening_cash REAL NOT NULL
                , opening_denominations TEXT NOT NULL
                , closed_at INTEGER
                , expected_cash REAL NOT NULL DEFAULT 0
                , actual_cash REAL NOT NULL DEFAULT 0
                , closing_denominations TEXT NOT NULL DEFAULT '{}'
                , difference_reason TEXT NOT NULL DEFAULT ''
                , sync_state INTEGER NOT NULL DEFAULT 0
                , sync_message TEXT
                -- grows with every change: a change made while the shift is being sent keeps it pending
                , revision INTEGER NOT NULL DEFAULT 0
            )""",
            // one open shift at a time
            "CREATE UNIQUE INDEX shifts_open_idx ON shifts ((closed_at IS NULL)) WHERE closed_at IS NULL",
            """CREATE TABLE expenses (
                id TEXT NOT NULL PRIMARY KEY
                , shift_id TEXT NOT NULL REFERENCES shifts (id) ON DELETE CASCADE
                , created_at INTEGER NOT NULL
                , amount REAL NOT NULL
                , description TEXT NOT NULL
            )""",
            "CREATE INDEX expenses_shift_id_idx ON expenses (shift_id)",
            """CREATE TABLE sales (
                id TEXT NOT NULL PRIMARY KEY
                , receipt_number TEXT NOT NULL UNIQUE
                , created_at INTEGER NOT NULL
                , shift_id TEXT REFERENCES shifts (id)
                , payment_method TEXT NOT NULL
                , subtotal REAL NOT NULL
                , discount_total REAL NOT NULL
                , service_charge REAL NOT NULL
                , tax_name TEXT NOT NULL
                , tax_rate REAL NOT NULL
                , tax_is_inclusive INTEGER NOT NULL
                , tax_total REAL NOT NULL
                , fees TEXT NOT NULL
                , rounding REAL NOT NULL
                , grand_total REAL NOT NULL
                , paid_amount REAL NOT NULL
                , note TEXT NOT NULL
                , cashier_name TEXT NOT NULL
                , sync_state INTEGER NOT NULL DEFAULT 0
                , sync_message TEXT
            )""",
            "CREATE INDEX sales_created_at_idx ON sales (created_at)",
            "CREATE INDEX sales_shift_id_idx ON sales (shift_id)",
            "CREATE INDEX sales_unsent_idx ON sales (sync_state) WHERE sync_state <> 1",
            """CREATE TABLE sale_items (
                sale_id TEXT NOT NULL REFERENCES sales (id) ON DELETE CASCADE
                , line INTEGER NOT NULL
                , product_id TEXT NOT NULL
                , product_name TEXT NOT NULL
                , variant_name TEXT
                , quantity REAL NOT NULL
                , unit_price REAL NOT NULL
                , discount_amount REAL NOT NULL
                , PRIMARY KEY (sale_id, line)
            ) WITHOUT ROWID""",
            """CREATE TABLE returns (
                id TEXT NOT NULL PRIMARY KEY
                , sale_id TEXT NOT NULL REFERENCES sales (id) ON DELETE CASCADE
                , created_at INTEGER NOT NULL
                , shift_id TEXT REFERENCES shifts (id)
                , refund_method TEXT NOT NULL
                , reason TEXT NOT NULL
                , refund_amount REAL NOT NULL
                , sync_state INTEGER NOT NULL DEFAULT 0
                , sync_message TEXT
            )""",
            "CREATE INDEX returns_sale_id_idx ON returns (sale_id)",
            "CREATE INDEX returns_shift_id_idx ON returns (shift_id)",
            """CREATE TABLE return_items (
                return_id TEXT NOT NULL REFERENCES returns (id) ON DELETE CASCADE
                , line INTEGER NOT NULL
                , product_id TEXT NOT NULL
                , name TEXT NOT NULL
                , quantity REAL NOT NULL
                , unit_price REAL NOT NULL
                , PRIMARY KEY (return_id, line)
            ) WITHOUT ROWID""",
        )
    }
}

internal fun <T> SQLiteDatabase.list(sql: String, vararg args: Any?, map: Cursor.() -> T): List<T> =
    rawQueryWithFactory({ _, driver, editTable, query ->
        // rawQuery compares every argument as text; this keeps numbers numbers
        args.forEachIndexed { i, arg ->
            when (arg) {
                null -> query.bindNull(i + 1)
                is Long -> query.bindLong(i + 1, arg)
                is Int -> query.bindLong(i + 1, arg.toLong())
                is Double -> query.bindDouble(i + 1, arg)
                else -> query.bindString(i + 1, arg.toString())
            }
        }
        android.database.sqlite.SQLiteCursor(driver, editTable, query)
    }, sql, null, "").use { cursor -> buildList(cursor.count) { while (cursor.moveToNext()) add(cursor.map()) } }

internal fun <T> SQLiteDatabase.first(sql: String, vararg args: Any?, map: Cursor.() -> T): T? = list(sql, *args, map = map).firstOrNull()

internal fun Cursor.text(column: String): String = getString(getColumnIndexOrThrow(column))

internal fun Cursor.textOrNull(column: String): String? = getString(getColumnIndexOrThrow(column))

internal fun Cursor.double(column: String): Double = getDouble(getColumnIndexOrThrow(column))

internal fun Cursor.doubleOrNull(column: String): Double? = getColumnIndexOrThrow(column).let { if (isNull(it)) null else getDouble(it) }

internal fun Cursor.long(column: String): Long = getLong(getColumnIndexOrThrow(column))

internal fun Cursor.longOrNull(column: String): Long? = getColumnIndexOrThrow(column).let { if (isNull(it)) null else getLong(it) }

internal fun Cursor.flag(column: String): Boolean = long(column) != 0L

internal fun values(vararg pairs: Pair<String, Any?>) = ContentValues(pairs.size).apply {
    pairs.forEach { (key, value) ->
        when (value) {
            null -> putNull(key)
            is String -> put(key, value)
            is Double -> put(key, value)
            is Long -> put(key, value)
            is Int -> put(key, value)
            is Boolean -> put(key, if (value) 1 else 0)
            else -> error("$key: ${value::class}")
        }
    }
}
