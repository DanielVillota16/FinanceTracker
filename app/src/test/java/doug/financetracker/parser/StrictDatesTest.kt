package doug.financetracker.parser

import doug.financetracker.domain.parser.ParserUtils
import org.junit.Assert.*
import org.junit.Test

class StrictDatesTest {
    @Test fun invalidFebruaryDoesNotBecomeAnotherDay() {
        val warnings = mutableListOf<String>()
        assertNull(ParserUtils.extractTimestamp("31/02/2026 12:58", warnings))
        assertTrue(warnings.isNotEmpty())
    }

    @Test fun hyphenatedTimestampKeepsSeconds() {
        val warnings = mutableListOf<String>()
        val actual = ParserUtils.extractTimestamp("29-02-2024 08:02:07", warnings)
        assertNotNull(actual)
        assertEquals(ParserUtils.extractTimestamp("2024-02-29 08:02:07", warnings), actual)
        assertTrue(warnings.isEmpty())
    }
}
