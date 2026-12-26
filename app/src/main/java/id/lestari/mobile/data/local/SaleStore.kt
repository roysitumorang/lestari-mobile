package id.lestari.mobile.data.local

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import id.lestari.mobile.data.model.ReturnItem
import id.lestari.mobile.data.model.Sale
import id.lestari.mobile.data.model.SaleFee
import id.lestari.mobile.data.model.SaleItem
import id.lestari.mobile.data.model.SaleReturn
import id.lestari.mobile.data.model.SyncState
import id.lestari.mobile.domain.round2
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import org.json.JSONArray

/** What can still come back of a product of a sale, at the average price paid for one. */
data class Returnable(val productId: String, val name: String, val left: Double, val unitPrice: Double)

/** The sales and returns made on this phone. */
class SaleStore(private val database: Database, private val meta: MetaStore) {

    /** Stores a sale with the next receipt number and takes its stock. [make] gets the number. */
    fun create(at: Instant, make: (receiptNumber: String) -> Sale): Sale = database.write {
        val sale = make(nextReceiptNumber(at))
        insertOrThrow(
            "sales", null,
            values(
                "id" to sale.id, "receipt_number" to sale.receiptNumber, "created_at" to sale.createdAt.toEpochMilli(), "shift_id" to sale.shiftId,
                "payment_method" to sale.paymentMethod, "subtotal" to sale.subtotal, "discount_total" to sale.discountTotal,
                "service_charge" to sale.serviceCharge, "tax_name" to sale.taxName, "tax_rate" to sale.taxRate, "tax_is_inclusive" to sale.taxIsInclusive,
                "tax_total" to sale.taxTotal, "fees" to sale.fees.toJson { jsonOf("fee_name" to it.name, "amount" to it.amount) }.toString(),
                "rounding" to sale.rounding, "grand_total" to sale.grandTotal, "paid_amount" to sale.paidAmount, "note" to sale.note,
                "cashier_name" to sale.cashierName,
            ),
        )
        sale.items.forEachIndexed { line, item ->
            insertOrThrow(
                "sale_items", null,
                values(
                    "sale_id" to sale.id, "line" to line, "product_id" to item.productId, "product_name" to item.productName, "variant_name" to item.variantName,
                    "quantity" to item.quantity, "unit_price" to item.unitPrice, "discount_amount" to item.discountAmount,
                ),
            )
            changeStock(item.productId, -item.quantity)
        }
        sale
    }

    /** S/20261226/K7QX-0001: the letters are this phone's, so two phones never make the same number. */
    private fun SQLiteDatabase.nextReceiptNumber(at: Instant): String {
        val code = first("SELECT value FROM meta WHERE key = ?", MetaStore.PHONE_CODE) { getString(0) }
            ?: List(4) { CODE_LETTERS.random() }.joinToString("").also { putMeta(MetaStore.PHONE_CODE, it) }
        val start = "S/" + DAY.format(at.atZone(ZoneId.systemDefault())) + "/" + code + "-"
        val last = first("SELECT MAX(CAST(SUBSTR(receipt_number, ?) AS INTEGER)) FROM sales WHERE receipt_number LIKE ?", start.length + 1, "$start%") { getInt(0) } ?: 0
        return start + "%04d".format(last + 1)
    }

    /** The sales of a day, or those whose receipt number contains [text]; newest first. */
    fun find(day: LocalDate?, text: String = "", limit: Int = 500): List<Sale> {
        val zone = ZoneId.systemDefault()
        val from = day?.atStartOfDay(zone)?.toInstant()?.toEpochMilli() ?: 0
        val to = day?.plusDays(1)?.atStartOfDay(zone)?.toInstant()?.toEpochMilli() ?: Long.MAX_VALUE
        val db = database.readableDatabase
        return db.list(
            "SELECT * FROM sales WHERE created_at >= ? AND created_at < ? AND receipt_number LIKE ? ORDER BY created_at DESC, id DESC LIMIT ?",
            from, to, "%" + text.trim() + "%", limit,
        ) { sale(db) }
    }

    fun byId(id: String): Sale? = database.readableDatabase.let { db -> db.first("SELECT * FROM sales WHERE id = ?", id) { sale(db) } }

    fun unsent(limit: Int): List<Sale> = database.readableDatabase.let { db ->
        db.list("SELECT * FROM sales WHERE sync_state <> 1 ORDER BY created_at, id LIMIT ?", limit) { sale(db) }
    }

    private fun Cursor.sale(db: SQLiteDatabase): Sale {
        val id = text("id")
        return Sale(
            id = id,
            receiptNumber = text("receipt_number"),
            createdAt = Instant.ofEpochMilli(long("created_at")),
            shiftId = textOrNull("shift_id"),
            paymentMethod = text("payment_method"),
            items = db.list("SELECT * FROM sale_items WHERE sale_id = ? ORDER BY line", id) {
                SaleItem(text("product_id"), text("product_name"), textOrNull("variant_name"), double("quantity"), double("unit_price"), double("discount_amount"))
            },
            subtotal = double("subtotal"),
            discountTotal = double("discount_total"),
            serviceCharge = double("service_charge"),
            taxName = text("tax_name"),
            taxRate = double("tax_rate"),
            taxIsInclusive = flag("tax_is_inclusive"),
            taxTotal = double("tax_total"),
            fees = JSONArray(text("fees")).map { SaleFee(it.getString("fee_name"), it.getDouble("amount")) },
            rounding = double("rounding"),
            grandTotal = double("grand_total"),
            paidAmount = double("paid_amount"),
            note = text("note"),
            cashierName = text("cashier_name"),
            syncState = SyncState.entries[long("sync_state").toInt()],
            syncMessage = textOrNull("sync_message"),
        )
    }

    /** What is left to return of a sale, priced as the server does it: what was paid for the product, over how many. */
    fun returnable(sale: Sale): List<Returnable> {
        val returned = returnsOf(sale.id).flatMap { it.items }.groupBy { it.productId }.mapValues { (_, items) -> items.sumOf { it.quantity } }
        return sale.items.groupBy { it.productId }.map { (productId, items) ->
            val quantity = items.sumOf { it.quantity }
            val paid = items.sumOf { round2(it.quantity * it.unitPrice - it.discountAmount) }
            Returnable(productId, items.first().displayName, quantity - (returned[productId] ?: 0.0), round2(paid / quantity))
        }
    }

    /** Stores a return and puts the goods back in stock. */
    fun createReturn(request: SaleReturn) = database.write {
        insertOrThrow(
            "returns", null,
            values(
                "id" to request.id, "sale_id" to request.saleId, "created_at" to request.createdAt.toEpochMilli(), "shift_id" to request.shiftId,
                "refund_method" to request.refundMethod, "reason" to request.reason, "refund_amount" to request.refundAmount,
            ),
        )
        request.items.forEachIndexed { line, item ->
            insertOrThrow(
                "return_items", null,
                values("return_id" to request.id, "line" to line, "product_id" to item.productId, "name" to item.name, "quantity" to item.quantity, "unit_price" to item.unitPrice),
            )
            changeStock(item.productId, item.quantity)
        }
    }

    fun returnsOf(saleId: String): List<SaleReturn> = returns("WHERE sale_id = ? ORDER BY created_at, id", saleId)

    /** Unsent returns, except those whose sale the server doesn't have yet. */
    fun unsentReturns(limit: Int): List<SaleReturn> =
        returns("WHERE sync_state <> 1 AND sale_id IN (SELECT id FROM sales WHERE sync_state = 1) ORDER BY created_at, id LIMIT ?", limit)

    private fun returns(condition: String, vararg args: Any?): List<SaleReturn> = database.readableDatabase.let { db ->
        db.list("SELECT * FROM returns $condition", *args) {
            val id = text("id")
            SaleReturn(
                id, text("sale_id"), Instant.ofEpochMilli(long("created_at")), textOrNull("shift_id"), text("refund_method"), text("reason"),
                db.list("SELECT * FROM return_items WHERE return_id = ? ORDER BY line", id) {
                    ReturnItem(text("product_id"), text("name"), double("quantity"), double("unit_price"))
                },
                SyncState.entries[long("sync_state").toInt()], textOrNull("sync_message"),
            )
        }
    }

    private companion object {
        /** Without letters and digits that look alike. */
        const val CODE_LETTERS = "ACDEFGHJKLMNPQRTUVWXY34679"
        val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd")
    }
}
