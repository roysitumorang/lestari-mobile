package id.lestari.mobile.domain

import java.security.SecureRandom
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.floor

private val indonesian = Locale.forLanguageTag("id-ID")

/** Rounds an amount to cents, halves away from zero, as the server does. */
fun round2(value: Double): Double = if (value < 0) -round2(-value) else floor(value * 100 + 0.5) / 100

/** Rp 12.500 in both languages: it is how prices are written in the shop. */
fun rupiah(value: Double): String = (if (value < 0) "-Rp " else "Rp ") + number(abs(value))

/** 1.250 or 2,5: at most three decimals. */
fun number(value: Double): String = NumberFormat.getNumberInstance(indonesian).apply { maximumFractionDigits = 3 }.format(value)

/** What someone typed as a number: dots group thousands and a comma starts the decimals. Null when it isn't one. */
fun parseNumber(text: String): Double? = text.trim().replace(".", "").replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

private val random = SecureRandom()

/** A UUID version 7, like the ids the server makes: they sort by the time they were made. */
fun newId(now: Long = System.currentTimeMillis()): String {
    val high = (now shl 16) or 0x7000L or (random.nextLong() and 0x0fffL)
    val low = (random.nextLong() and 0x3fffffffffffffffL) or Long.MIN_VALUE
    return UUID(high, low).toString()
}
