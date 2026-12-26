package id.lestari.mobile.data.repository

import android.net.Uri
import id.lestari.mobile.data.local.MetaStore
import id.lestari.mobile.data.local.SaleStore
import id.lestari.mobile.data.local.Session
import id.lestari.mobile.data.local.ShiftStore
import id.lestari.mobile.data.local.SyncStore
import id.lestari.mobile.data.local.jsonOf
import id.lestari.mobile.data.local.toJson
import id.lestari.mobile.data.model.Denominations
import id.lestari.mobile.data.model.Sale
import id.lestari.mobile.data.model.SaleReturn
import id.lestari.mobile.data.model.Shift
import id.lestari.mobile.data.remote.Api
import id.lestari.mobile.data.remote.SessionExpiredException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Sends what was recorded and downloads what changed, when the cashier asks for it. Every record has an id made on the
 * phone, so one that is sent twice (the answer got lost) is stored once.
 */
class SyncRepository(
    private val api: Api,
    private val session: Session,
    private val meta: MetaStore,
    private val shifts: ShiftStore,
    private val sales: SaleStore,
    private val store: SyncStore,
) {
    private val mutex = Mutex()

    /** Returns how many records the server refused. */
    suspend fun sync(): Int = mutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                upload()
                download()
            } catch (e: SessionExpiredException) {
                session.signOut()
                throw e
            }
            store.unsent().failed
        }
    }

    private fun upload() {
        // shifts first: sales refer to them; and sales before returns
        val openOrChanged = shifts.unsent()
        if (openOrChanged.isNotEmpty()) {
            send("shifts", openOrChanged.map { it.first }.toJson(::encode), openOrChanged.associate { (shift, revision) -> shift.id to revision })
        }
        inBatches({ sales.unsent(Int.MAX_VALUE) }) { send("sales", it.toJson(::encode)) }
        inBatches({ sales.unsentReturns(Int.MAX_VALUE) }) { send("returns", it.toJson(::encode)) }
    }

    private fun <T> inBatches(read: () -> List<T>, send: (List<T>) -> Unit) = read().chunked(BATCH).forEach(send)

    private fun send(kind: String, records: JSONArray, revisions: Map<String, Long> = emptyMap()) =
        store.saveResults(api.call("POST", "/sync", JSONObject().put(kind, records)), revisions)

    private fun download() {
        val branchId = checkNotNull(session.account.value).branchId
        // products of another branch have other prices and stock: start over
        val since = meta.syncedAt?.takeIf { meta.branchId == branchId }
        val at = Instant.now()
        store.saveDownload(api.call("GET", "/sync" + if (since == null) "" else "?since=" + Uri.encode(since)), branchId, at)
    }

    private fun encode(shift: Shift) = jsonOf(
        "id" to shift.id,
        "cash_drawer_id" to shift.cashDrawerId,
        "opened_at" to time(shift.openedAt),
        "opening_cash" to shift.openingCash,
        "opening_denominations" to encode(shift.openingDenominations),
        "expenses" to shift.expenses.toJson { jsonOf("id" to it.id, "created_at" to time(it.createdAt), "amount" to it.amount, "description" to it.description) },
    ).apply {
        if (shift.closedAt != null) {
            put("closed_at", time(shift.closedAt))
            put("expected_cash", shift.expectedCash)
            put("actual_cash", shift.actualCash)
            put("closing_denominations", encode(shift.closingDenominations))
            put("difference_reason", shift.differenceReason)
        }
    }

    private fun encode(denominations: Denominations) = denominations.entries.toList().toJson { jsonOf("value" to it.key, "quantity" to it.value) }

    private fun encode(sale: Sale) = jsonOf(
        "id" to sale.id,
        "receipt_number" to sale.receiptNumber,
        "created_at" to time(sale.createdAt),
        "shift_id" to sale.shiftId,
        "payment_method" to sale.paymentMethod,
        "items" to sale.items.toJson {
            jsonOf(
                "product_id" to it.productId, "product_name" to it.productName, "variant_name" to it.variantName.orEmpty(), "quantity" to it.quantity,
                "unit_price" to it.unitPrice, "discount_amount" to it.discountAmount,
            )
        },
        "discount_total" to sale.discountTotal,
        "service_charge" to sale.serviceCharge,
        "tax_name" to sale.taxName,
        "tax_rate" to sale.taxRate,
        "tax_is_inclusive" to sale.taxIsInclusive,
        "tax_total" to sale.taxTotal,
        "fees" to sale.fees.toJson { jsonOf("fee_name" to it.name, "amount" to it.amount) },
        "rounding" to sale.rounding,
        "grand_total" to sale.grandTotal,
        "paid_amount" to sale.paidAmount,
        "note" to sale.note,
    )

    private fun encode(item: SaleReturn) = jsonOf(
        "id" to item.id,
        "sale_id" to item.saleId,
        "created_at" to time(item.createdAt),
        "shift_id" to item.shiftId,
        "refund_method" to item.refundMethod,
        "reason" to item.reason,
        "items" to item.items.toJson { jsonOf("product_id" to it.productId, "quantity" to it.quantity) },
    )

    private fun time(at: Instant): String = DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(at.atZone(ZoneId.systemDefault()))

    private companion object {
        const val BATCH = 200
    }
}
