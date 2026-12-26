package id.lestari.mobile.ui.sales

import android.content.Context
import id.lestari.mobile.R
import id.lestari.mobile.data.model.Sale
import id.lestari.mobile.data.model.StoreInfo
import id.lestari.mobile.data.printer.PrinterSettings
import id.lestari.mobile.data.printer.ReceiptLine
import id.lestari.mobile.domain.number
import id.lestari.mobile.domain.rupiah
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** A receipt as plain text, to send in a chat. */
fun receiptText(context: Context, sale: Sale, store: StoreInfo): String = receiptLines(context, sale, store).joinToString("\n", transform = ReceiptLine::text)

/** A receipt in lines of at most [columns] characters. */
fun receiptLines(context: Context, sale: Sale, store: StoreInfo, columns: Int = PrinterSettings.NARROW): List<ReceiptLine> {
    val line = "-".repeat(columns)
    fun wrap(text: String) = wrap(text, columns)
    fun center(text: String) = wrap(text).map { " ".repeat((columns - it.length) / 2) + it }
    fun pair(left: String, right: String) =
        if (left.length + right.length < columns) listOf(left + " ".repeat(columns - left.length - right.length) + right) else wrap(left) + right.padStart(columns)
    val time = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").format(sale.createdAt.atZone(ZoneId.systemDefault()))
    val name = center(store.name)
    val total = pair(context.getString(R.string.total).uppercase(), rupiah(sale.grandTotal))
    return buildList {
        if (store.name.isNotEmpty()) addAll(name)
        listOfNotNull(store.address, store.phone, store.headerNote).forEach { addAll(center(it)) }
        add(line)
        add(sale.receiptNumber)
        add(time)
        add(context.getString(R.string.cashier) + ": " + sale.cashierName)
        add(line)
        sale.items.forEach { item ->
            addAll(wrap(item.displayName))
            addAll(pair(" " + number(item.quantity) + " x " + number(item.unitPrice), number(item.quantity * item.unitPrice)))
            if (item.discountAmount > 0) addAll(pair(" " + context.getString(R.string.discount), "-" + number(item.discountAmount)))
        }
        add(line)
        addAll(pair(context.getString(R.string.subtotal), number(sale.subtotal)))
        if (sale.discountTotal > 0) addAll(pair(context.getString(R.string.discount), "-" + number(sale.discountTotal)))
        if (sale.serviceCharge > 0) addAll(pair(context.getString(R.string.service_charge), number(sale.serviceCharge)))
        sale.fees.forEach { addAll(pair(it.name, number(it.amount))) }
        if (sale.taxTotal > 0) addAll(pair(context.getString(if (sale.taxIsInclusive) R.string.tax_included else R.string.tax, number(sale.taxRate)), number(sale.taxTotal)))
        if (sale.rounding != 0.0) addAll(pair(context.getString(R.string.rounding), number(sale.rounding)))
        addAll(total)
        addAll(pair(context.getString(paymentName(sale.paymentMethod)), number(sale.paidAmount)))
        if (sale.change > 0) addAll(pair(context.getString(R.string.change), number(sale.change)))
        if (sale.note.isNotEmpty()) addAll(wrap(context.getString(R.string.note) + ": " + sale.note))
        store.footerNote?.let {
            add(line)
            addAll(center(it))
        }
    }.map { ReceiptLine(it, isBold = it in name || it in total) }
}

/** Breaks a text at spaces into lines that fit; a longer word is cut. */
internal fun wrap(text: String, width: Int): List<String> {
    val lines = mutableListOf("")
    text.split(Regex("\\s+")).flatMap { it.chunked(width) }.forEach { word ->
        val last = lines.last()
        when {
            last.isEmpty() -> lines[lines.lastIndex] = word
            last.length + 1 + word.length <= width -> lines[lines.lastIndex] = "$last $word"
            else -> lines += word
        }
    }
    return lines
}
