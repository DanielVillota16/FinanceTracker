package doug.financetracker.transactions

import doug.financetracker.domain.model.Tag
import doug.financetracker.domain.model.Transaction
import doug.financetracker.domain.model.TransactionDetails
import doug.financetracker.domain.repository.TagRepository
import doug.financetracker.domain.repository.TransactionRepository
import doug.financetracker.domain.usecase.DeleteTransaction
import doug.financetracker.domain.usecase.ObserveTransactionDetails
import doug.financetracker.ui.screens.transactions.DateFilter
import doug.financetracker.ui.screens.transactions.TransactionsViewModel
import doug.financetracker.ui.screens.transactions.TypeFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionsFilterTest {

    private class FakeTransactions(val rows: List<TransactionDetails> = emptyList()) : TransactionRepository {
        override fun observeDetails(): Flow<List<TransactionDetails>> = flowOf(rows)
        override suspend fun getDetails(id: Long): TransactionDetails? = null
        override suspend fun create(transaction: Transaction): Long = 1L
        override suspend fun update(transaction: Transaction) = Unit
        override suspend fun delete(id: Long) = Unit
    }

    private class FakeTags : TagRepository {
        override fun observeTags(): Flow<List<Tag>> =
            flowOf(listOf(Tag(id = 7L, name = "comida")))
        override suspend fun getOrCreate(name: String): Long = 7L
        override suspend fun delete(tag: Tag) = Unit
    }

    @Test fun singleLocalDayIncludesBothEdgesAndFiltersTotals() = runTest {
        val date = java.time.LocalDate.of(2026, 3, 8)
        val zone = java.time.ZoneId.of("America/New_York")
        val previous = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(zone))
            val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
            val end = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val repo = FakeTransactions(listOf(start - 1, start, end - 1, end).map {
                TransactionDetails(Transaction(type = doug.financetracker.domain.model.TransactionType.EXPENSE,
                    amount = 150, dateTime = it))
            })
            val vm = TransactionsViewModel(ObserveTransactionDetails(repo), FakeTags(), DeleteTransaction(repo))
            val watching = backgroundScope.launch { vm.state.collect {} }
            val day = date.toEpochDay() * 86_400_000
            vm.selectRange(day, day)
            runCurrent()
            assertEquals(listOf(start, end - 1), vm.state.value.items.map { it.transaction.dateTime })
            assertEquals(300L, vm.state.value.totals.totalExpenses)
            vm.clearFilters()
            runCurrent()
            assertNull(vm.state.value.range)
            assertEquals(4, vm.state.value.items.size)
            watching.cancel()
        } finally {
            java.util.TimeZone.setDefault(previous)
        }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `set then clear returns to defaults`() = runTest {
        val repo = FakeTransactions()
        val vm = TransactionsViewModel(
            ObserveTransactionDetails(repo),
            FakeTags(),
            DeleteTransaction(repo)
        )
        val watching = launch { vm.state.collect {} }
        advanceUntilIdle()

        vm.onQueryChange("pollo")
        vm.onTypeFilterChange(TypeFilter.EXPENSE)
        vm.onTagFilterChange(7L)
        vm.onDateFilterChange(DateFilter.LAST_30_DAYS)
        advanceUntilIdle()

        val filtered = vm.state.first()
        assertEquals("pollo", filtered.query)
        assertEquals(TypeFilter.EXPENSE, filtered.typeFilter)
        assertEquals(7L, filtered.tagFilterId)
        assertEquals(DateFilter.LAST_30_DAYS, filtered.dateFilter)

        vm.clearFilters()
        advanceUntilIdle()

        val cleared = vm.state.first()
        assertEquals("", cleared.query)
        assertEquals(TypeFilter.ALL, cleared.typeFilter)
        assertNull(cleared.tagFilterId)
        assertEquals(DateFilter.ALL, cleared.dateFilter)
        watching.cancel()
    }
}
