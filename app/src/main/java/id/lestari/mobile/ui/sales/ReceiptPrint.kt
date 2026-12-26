package id.lestari.mobile.ui.sales

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import id.lestari.mobile.R
import id.lestari.mobile.data.model.Sale
import id.lestari.mobile.data.model.StoreInfo
import id.lestari.mobile.domain.number
import id.lestari.mobile.domain.rupiah
import java.io.FileOutputStream
import java.io.IOException
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val COLUMNS = 32

/** A receipt as 32 columns of plain text: the width of 58 mm paper, and readable in a chat. */
fun receiptText(context: Context, sale: Sale, store: StoreInfo): String {
    val line = "-".repeat(COLUMNS)
    fun center(text: String) = wrap(text).map { " ".repeat((COLUMNS - it.length) / 2) + it }
    fun pair(left: String, right: String) =
        if (left.length + right.length < COLUMNS) listOf(left + " ".repeat(COLUMNS - left.length - right.length) + right) else wrap(left) + right.padStart(COLUMNS)
    val time = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").format(sale.createdAt.atZone(ZoneId.systemDefault()))
    return buildList {
        listOfNotNull(store.name.ifEmpty { null }, store.address, store.phone, store.headerNote).forEach { addAll(center(it)) }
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
        addAll(pair(context.getString(R.string.total).uppercase(), rupiah(sale.grandTotal)))
        addAll(pair(context.getString(paymentName(sale.paymentMethod)), number(sale.paidAmount)))
        if (sale.change > 0) addAll(pair(context.getString(R.string.change), number(sale.change)))
        if (sale.note.isNotEmpty()) addAll(wrap(context.getString(R.string.note) + ": " + sale.note))
        store.footerNote?.let {
            add(line)
            addAll(center(it))
        }
    }.joinToString("\n")
}

/** Breaks a text at spaces into lines that fit; a longer word is cut. */
internal fun wrap(text: String, width: Int = COLUMNS): List<String> {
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

/** Opens Android's print dialog, which knows the printers installed on the phone, with a receipt on 58 mm paper. */
fun printReceipt(context: Context, sale: Sale, store: StoreInfo) {
    val name = sale.receiptNumber.replace('/', '-')
    val lines = receiptText(context, sale, store).lines()
    val height = (lines.size * LINE + 2 * MARGIN).toInt()
    val paper = PrintAttributes.MediaSize("receipt_58mm", "58 mm", WIDTH * 1000 / 72, maxOf(height, WIDTH + 1) * 1000 / 72)
    context.getSystemService(PrintManager::class.java).print(
        name, ReceiptAdapter(name, lines, height), PrintAttributes.Builder().setMediaSize(paper).setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .setColorMode(PrintAttributes.COLOR_MODE_MONOCHROME).build(),
    )
}

// in points: 58 mm paper, of which 48 mm are printed
private const val WIDTH = 164
private const val MARGIN = 14f
private const val LINE = 9.5f

private class ReceiptAdapter(private val name: String, private val lines: List<String>, private val height: Int) : PrintDocumentAdapter() {
    override fun onLayout(old: PrintAttributes?, new: PrintAttributes, cancel: CancellationSignal, callback: LayoutResultCallback, extras: Bundle?) =
        callback.onLayoutFinished(PrintDocumentInfo.Builder("$name.pdf").setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(1).build(), false)

    override fun onWrite(pages: Array<out PageRange>, target: ParcelFileDescriptor, cancel: CancellationSignal, callback: WriteResultCallback) {
        val document = receiptPdf(lines, height)
        try {
            FileOutputStream(target.fileDescriptor).use(document::writeTo)
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: IOException) {
            callback.onWriteFailed(e.message)
        } finally {
            document.close()
        }
    }
}

private fun receiptPdf(lines: List<String>, height: Int): PdfDocument = PdfDocument().apply {
    val page = startPage(PdfDocument.PageInfo.Builder(WIDTH, height, 1).create())
    val paint = Paint().apply { typeface = Typeface.MONOSPACE }
    paint.textSize = 10f
    paint.textSize = 10f * (WIDTH - 2 * MARGIN) / paint.measureText("0".repeat(COLUMNS))
    lines.forEachIndexed { i, text -> page.canvas.drawText(text, MARGIN, MARGIN + LINE * (i + 0.8f), paint) }
    finishPage(page)
}
