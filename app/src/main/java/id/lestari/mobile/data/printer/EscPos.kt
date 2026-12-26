package id.lestari.mobile.data.printer

import java.io.ByteArrayOutputStream
import java.text.Normalizer

/** One line of a receipt, at most as long as the paper is wide. */
data class ReceiptLine(val text: String, val isBold: Boolean = false)

/** ESC/POS, the language of receipt printers. Only commands that the cheapest printers know as well. */
object EscPos {
    private const val ESC = 0x1B
    private const val GS = 0x1D

    /** [canCut]: 80 mm printers cut the paper, 58 mm ones are torn off by hand. */
    fun encode(lines: List<ReceiptLine>, canCut: Boolean): ByteArray = ByteArrayOutputStream().apply {
        command(ESC, '@'.code) // forget what an earlier print set
        var isBold = false
        lines.forEach { line ->
            if (line.isBold != isBold) {
                isBold = line.isBold
                command(ESC, 'E'.code, if (isBold) 1 else 0)
            }
            write(ascii(line.text).toByteArray(Charsets.US_ASCII))
            write('\n'.code)
        }
        if (isBold) command(ESC, 'E'.code, 0)
        // up to the edge where the paper is torn
        command(ESC, 'd'.code, 4)
        if (canCut) command(GS, 'V'.code, 66, 0)
    }.toByteArray()

    private fun ByteArrayOutputStream.command(vararg bytes: Int) = bytes.forEach(::write)

    /** Printers disagree on every other character. Each one becomes exactly one, so the columns stay straight. */
    internal fun ascii(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD).filterNot { Character.getType(it) == Character.NON_SPACING_MARK.toInt() }.map {
        when (it) {
            in ' '..'~' -> it
            '×' -> 'x'
            '–', '—', '−' -> '-'
            '‘', '’' -> '\''
            '“', '”' -> '"'
            '…', '·', '•' -> '.'
            '\u00A0' -> ' '
            else -> '?'
        }
    }.joinToString("")
}
