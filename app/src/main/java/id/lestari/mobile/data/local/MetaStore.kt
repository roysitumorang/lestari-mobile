package id.lestari.mobile.data.local

import android.database.sqlite.SQLiteDatabase
import id.lestari.mobile.data.model.CashDrawer
import id.lestari.mobile.data.model.Category
import id.lestari.mobile.data.model.Discount
import id.lestari.mobile.data.model.Fee
import id.lestari.mobile.data.model.PaymentMethod
import id.lestari.mobile.data.model.Rounding
import id.lestari.mobile.data.model.ServiceCharge
import id.lestari.mobile.data.model.ShopSettings
import id.lestari.mobile.data.model.StoreInfo
import id.lestari.mobile.data.model.TaxRule
import java.time.Instant
import org.json.JSONObject

/** Single values: when the phone last synced, its receipt code, and the short lists and settings of the shop. */
class MetaStore(private val database: Database) {

    fun get(key: String): String? = database.readableDatabase.first("SELECT value FROM meta WHERE key = ?", key) { getString(0) }

    fun put(key: String, value: String) = database.write { putMeta(key, value) }

    /** The time the server gave with the last download; the next one asks for what changed since. */
    val syncedAt: String? get() = get(SYNCED_AT)

    val lastSync: Instant? get() = get(LAST_SYNC)?.let { Instant.ofEpochMilli(it.toLong()) }

    /** The branch the products belong to. */
    val branchId: String? get() = get(BRANCH_ID)

    fun settings(): ShopSettings {
        val json = JSONObject(get(LISTS) ?: return ShopSettings())
        val settings = json.obj("settings")
        val store = settings.obj("store")
        val receipt = settings.obj("receipt")
        val tax = settings.obj("default_tax")
        val service = settings.obj("service_charge")
        val rounding = settings.obj("rounding")
        return ShopSettings(
            store = StoreInfo(
                store.text("name"), store.textOrNull("address"), store.textOrNull("phone"), store.optBoolean("allow_negative_stock"),
                receipt.textOrNull("header_note"), receipt.textOrNull("footer_note"),
            ),
            tax = TaxRule(tax.optBoolean("is_enabled"), rate = tax.optDouble("rate", 0.0), isInclusive = tax.optBoolean("is_inclusive")),
            serviceCharge = ServiceCharge(service.optBoolean("is_enabled"), service.optDouble("rate", 0.0)),
            rounding = Rounding(rounding.optBoolean("is_enabled"), rounding.optString("mode", "nearest"), rounding.optDouble("multiple", 0.0)),
            categories = json.optJSONArray("categories").map { Category(it.getString("id"), it.text("name")) },
            discounts = json.optJSONArray("discounts").map { Discount(it.getString("id"), it.text("name"), it.text("type"), it.getDouble("value")) },
            fees = json.optJSONArray("fees").map { Fee(it.getString("id"), it.text("name"), it.text("amount_type"), it.getDouble("amount")) },
            paymentMethods = json.optJSONArray("payment_methods").map { PaymentMethod(it.getString("id"), it.text("name"), it.text("type")) },
            cashDrawers = json.optJSONArray("cash_drawers").map { CashDrawer(it.getString("id"), it.text("name")) },
        )
    }

    companion object {
        const val SYNCED_AT = "synced_at"
        const val LAST_SYNC = "last_sync"
        const val BRANCH_ID = "branch_id"
        const val LISTS = "lists"
        const val PHONE_CODE = "phone_code"
        val LIST_KEYS = listOf("settings", "categories", "discounts", "fees", "payment_methods", "cash_drawers")
    }
}

internal fun SQLiteDatabase.putMeta(key: String, value: String) {
    execSQL("INSERT INTO meta (key, value) VALUES (?, ?) ON CONFLICT (key) DO UPDATE SET value = excluded.value", arrayOf(key, value))
}
