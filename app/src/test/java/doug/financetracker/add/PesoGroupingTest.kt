package doug.financetracker.add

import androidx.compose.ui.text.AnnotatedString
import doug.financetracker.ui.screens.addtransaction.*
import org.junit.Assert.*
import org.junit.Test

class PesoGroupingTest {
    @Test fun commaGroupingAndCursorPositions() {
        for (length in 0..19) {
            val input = "1234567890123456789".take(length)
            val result = PesoGrouping.filter(AnnotatedString(input))
            val text = result.text
            val mapping = result.offsetMapping
            assertEquals(input.reversed().chunked(3).joinToString(",").reversed(), text.text)
            for (i in 0..length) assertEquals(i, mapping.transformedToOriginal(mapping.originalToTransformed(i)))
            for (i in 0..text.length) assertTrue(mapping.transformedToOriginal(i) in 0..length)
        }
        assertEquals("5,000", PesoGrouping.filter(AnnotatedString("5000")).text.text)
    }

    @Test fun pastedValuesStayWhole() {
        for (raw in listOf("5000", "$5,000", "5.000,00", "5,000.00")) assertEquals("5000", pesoDigits(raw))
        for (raw in listOf("-5000", "50x", "5,99", "99999999999999999999")) assertNull(pesoDigits(raw))
    }
}
