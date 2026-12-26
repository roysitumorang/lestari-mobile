package id.lestari.mobile

import androidx.compose.ui.text.AnnotatedString
import id.lestari.mobile.ui.common.ThousandsTransformation
import id.lestari.mobile.ui.sales.wrap
import id.lestari.mobile.ui.sell.cashSuggestions
import org.junit.Assert.assertEquals
import org.junit.Test

class FieldsTest {
    @Test
    fun dotsKeepTheCursorInPlace() {
        for ((digits, shown) in mapOf("4333.33" to "4.333,33", "-1500" to "-1.500", "-150" to "-150", "" to "", "5" to "5", "150" to "150", "1500" to "1.500", "15000" to "15.000", "1234567" to "1.234.567")) {
            val field = ThousandsTransformation.filter(AnnotatedString(digits))
            assertEquals(shown, field.text.text)
            assertEquals(shown.length, field.offsetMapping.originalToTransformed(digits.length))
            for (offset in 0..digits.length) {
                val there = field.offsetMapping.originalToTransformed(offset)
                assertEquals("$digits at $offset", offset, field.offsetMapping.transformedToOriginal(there))
            }
        }
    }

    @Test
    fun suggestsRoundAmountsAboveTheTotal() {
        assertEquals(listOf(113_000.0, 115_000.0, 120_000.0, 150_000.0), cashSuggestions(112_150.0))
        assertEquals(listOf(60_000.0, 100_000.0), cashSuggestions(50_000.0))
    }

    @Test
    fun receiptLinesFitThePaper() {
        assertEquals(listOf("Kaos polos", "lengan", "panjang"), wrap("Kaos polos lengan panjang", 10))
        assertEquals(listOf("aaaa", "aaaa", "aa b"), wrap("aaaaaaaaaa b", 4))
    }
}
