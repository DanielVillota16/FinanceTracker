package doug.financetracker.add

import doug.financetracker.domain.model.Account
import doug.financetracker.domain.model.PendingCandidate
import doug.financetracker.domain.model.PendingItem
import doug.financetracker.domain.model.SourceEvent
import doug.financetracker.domain.model.Tag
import doug.financetracker.domain.model.Transaction
import doug.financetracker.domain.model.TransactionDetails
import doug.financetracker.domain.parser.AccountHint
import doug.financetracker.domain.parser.Confidence
import doug.financetracker.domain.parser.Direction
import doug.financetracker.domain.parser.ParsedTransaction
import doug.financetracker.domain.parser.TransactionKind
import doug.financetracker.domain.repository.AccountRepository
import doug.financetracker.domain.repository.PendingReviewRepository
import doug.financetracker.domain.repository.TagRepository
import doug.financetracker.domain.repository.TransactionRepository
import doug.financetracker.ui.screens.addtransaction.AddTransactionViewModel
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
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Pending prefill must resolve the right account — and when nothing matches,
 * leave the picker empty with a warning instead of silently defaulting to
 * whatever account sorts first.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AddPrefillTest {

    private val mainDispatcher = StandardTestDispatcher()

    private class FakeAccounts(val list: List<Account>) : AccountRepository {
        override fun observeAccounts(): Flow<List<Account>> = flowOf(list)
        override suspend fun getAll(): List<Account> = list
        override suspend fun getById(id: Long): Account? = list.firstOrNull { it.id == id }
        override suspend fun create(account: Account): Long = error("unused")
        override suspend fun update(account: Account) = Unit
        override suspend fun delete(account: Account) = Unit
    }

    private class FakeTags : TagRepository {
        override fun observeTags(): Flow<List<Tag>> = flowOf(emptyList())
        override suspend fun getOrCreate(name: String): Long = 1L
        override suspend fun delete(tag: Tag) = Unit
    }

    private class FakeTransactions : TransactionRepository {
        override fun observeDetails(): Flow<List<TransactionDetails>> = flowOf(emptyList())
        override suspend fun getDetails(id: Long): TransactionDetails? = null
        override suspend fun create(transaction: Transaction): Long = 1L
        override suspend fun update(transaction: Transaction) = Unit
        override suspend fun delete(id: Long) = Unit
    }

    private class FakePending(val item: PendingItem) : PendingReviewRepository {
        override suspend fun <T> atomic(block: suspend () -> T): T = block()
        override fun observePending(): Flow<List<PendingItem>> = flowOf(listOf(item))
        override fun observeCandidates(): Flow<List<PendingCandidate>> = flowOf(emptyList())
        override suspend fun getItem(id: Long): PendingItem? = item.takeIf { it.id == id }
        override suspend fun confirm(id: Long, linkedTransactionId: Long) = Unit
        override suspend fun dismiss(id: Long) = Unit
        override suspend fun dismissCandidate(candidateId: Long) = Unit
        override suspend fun getCandidateForReview(reviewId: Long): PendingCandidate? = null
    }

    private fun pendingItem(hint: AccountHint?, institution: String) = PendingItem(
        id = 10L,
        sourceEvent = SourceEvent(
            id = 7L, sourceType = "SMS", sourceIdentifier = "Bancolombia",
            receivedAt = 9_000L, eventTime = 8_000L,
            rawContent = "raw", fingerprint = "fp"
        ),
        parsed = ParsedTransaction(
            amountPesos = 29_000L, direction = Direction.OUTGOING,
            transactionKind = TransactionKind.EXPENSE, institution = institution,
            sourceAccountHint = hint, destinationAccountHint = null,
            counterparty = "BOLD SA", timestampMillis = 8_000L,
            reference = null, confidence = Confidence.HIGH
        )
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private suspend fun kotlinx.coroutines.test.TestScope.prefilledState(
        item: PendingItem,
        accounts: List<Account>
    ): doug.financetracker.ui.screens.addtransaction.AddTransactionUiState {
        val vm = AddTransactionViewModel(
            editId = null,
            pendingId = 10L,
            transactions = FakeTransactions(),
            tagRepository = FakeTags(),
            accountRepository = FakeAccounts(accounts),
            pendingRepo = FakePending(item)
        )
        val watching = kotlinx.coroutines.CoroutineScope(mainDispatcher).launch {
            vm.state.collect {}
        }
        advanceUntilIdle()
        val state = vm.state.first()
        watching.cancel()
        return state
    }

    @Test
    fun `suffix hint prefills the matching account`() = runTest {
        val bancolombia = Account(
            id = 1, name = "Bancolombia", institution = "Bancolombia", identifierSuffix = "0757"
        )
        val state = prefilledState(
            pendingItem(AccountHint("0757"), "Bancolombia"),
            listOf(
                Account(id = 9, name = "BBVA", institution = "BBVA"),
                bancolombia
            )
        )
        assertEquals(1L, state.sourceAccountId)
        assertFalse(state.suppressAccountDefault)
        assertTrue(state.unmatchedHints.isEmpty())
    }

    @Test
    fun `institution fallback prefills without suffixes`() = runTest {
        val bancolombia = Account(id = 1, name = "Bancolombia", institution = "Bancolombia")
        val state = prefilledState(
            pendingItem(AccountHint("0757"), "Bancolombia"),
            listOf(
                Account(id = 9, name = "BBVA", institution = "BBVA"),
                bancolombia
            )
        )
        assertEquals(1L, state.sourceAccountId)
        assertTrue(state.unmatchedHints.isEmpty())
    }

    @Test
    fun `unmatched hint leaves picker empty with a warning`() = runTest {
        val state = prefilledState(
            pendingItem(AccountHint("0000"), "Bancolombia"),
            listOf(
                Account(id = 9, name = "BBVA", institution = "BBVA"),
                Account(id = 1, name = "Nequi", institution = "Nequi")
            )
        )
        // Not BBVA-by-default: no silent wrong account.
        assertNull(state.sourceAccountId)
        assertTrue(state.suppressAccountDefault)
        assertEquals(listOf("card ****0000"), state.unmatchedHints)
    }
}
