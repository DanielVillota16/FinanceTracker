package doug.financetracker.transactions

import doug.financetracker.domain.model.*
import doug.financetracker.ui.screens.transactions.*
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.*

class ChartTest {
    @Test fun totalsCountEachExpenseOnceAndIncludeEmptyDays() {
        val day = LocalDate.of(2026, 1, 1)
        val zone = ZoneId.of("America/Bogota")
        val stamp = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val tx = Transaction(type = TransactionType.EXPENSE, amount = 5000L, dateTime = stamp)
        val first = Tag(1, "A")
        val rows = listOf(
            TransactionDetails(tx, listOf(Tag(2, "B"), first)),
            TransactionDetails(tx.copy(type = TransactionType.INCOME)),
            TransactionDetails(tx.copy(type = TransactionType.TRANSFER)),
            TransactionDetails(tx.copy(dateTime = stamp + 2 * 86400000L))
        )
        val slices = categorySpending(rows)
        assertEquals(5000L, slices.single { it.category == first }.amount)
        assertEquals(10000L, slices.sumOf { it.amount })
        val state = TransactionsUiState(items = rows, range = DayRange(day, day.plusDays(2)))
        assertEquals(listOf(5000L, 0L, 5000L), dailySpending(state, zone).map { it.amount })
        val grouped = dailySpending(state.copy(range = DayRange(day, day.plusYears(2))), zone)
        assertEquals(10000L, grouped.sumOf { it.amount })
        assertEquals(day.plusYears(2), grouped.last().last)
    }
}
