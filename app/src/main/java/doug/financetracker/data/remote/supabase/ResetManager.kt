package doug.financetracker.data.remote.supabase

import doug.financetracker.data.local.database.FinanceDatabase
import doug.financetracker.data.local.entity.AccountEntity
import doug.financetracker.domain.model.SyncStatus
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Full-reset support (local wipe, optional remote wipe).
 *
 * Local wipe deletes every Room row — transactions, tags, accounts, source
 * evidence, candidates, tombstones — then reseeds the default accounts and
 * signs out (staying signed in with auto-sync on would immediately push
 * fresh imports as remote duplicates). Extra SMS senders are device config
 * and are intentionally kept.
 *
 * Remote wipe is opt-in and runs FIRST, so a failure leaves local data
 * untouched. Warning, by design: wiping local while keeping remote means the
 * next sync re-pushes everything as new remote rows.
 */
class ResetManager(
    private val db: FinanceDatabase,
    private val provider: SupabaseProvider,
    private val auth: AuthRepository
) {
    companion object {
        /** GitHub-style typed confirmation; exact match, case-sensitive. */
        const val CONFIRM_PHRASE = "delete my data"

        fun isConfirmPhraseValid(input: String): Boolean = input == CONFIRM_PHRASE
    }

    data class LocalCounts(
        val transactions: Int = 0,
        val sourceEvents: Int = 0,
        val candidates: Int = 0,
        val tags: Int = 0
    )

    data class RemoteCounts(
        val transactions: Int = 0,
        val tags: Int = 0,
        val accounts: Int = 0
    )

    suspend fun localCounts(): LocalCounts = withContext(Dispatchers.IO) {
        LocalCounts(
            transactions = db.transactionDao().count(),
            sourceEvents = db.sourceEventDao().count(),
            candidates = db.transactionCandidateDao().pendingCount(),
            tags = db.tagDao().count()
        )
    }

    suspend fun wipeLocalData() = withContext(Dispatchers.IO) {
        db.clearAllTables()
        reseedAccounts()
    }

    suspend fun signOut() {
        auth.signOut()
    }

    /**
     * Deletes the caller's backup rows remotely (FK order). Requires an
     * active session; throws otherwise, before anything is deleted.
     */
    suspend fun wipeRemote(): RemoteCounts {
        val client = provider.client
            ?: throw IllegalStateException("Supabase is not configured.")
        auth.currentSession()
            ?: throw IllegalStateException("Sign in to wipe the remote backup.")
        val pg = client.postgrest
        val links = pg.from("transaction_tags").select().decodeList<RemoteTransactionTag>()
        val transactions = pg.from("transactions").select().decodeList<RemoteTransaction>()
        val tags = pg.from("tags").select().decodeList<RemoteTag>()
        val accounts = pg.from("accounts").select().decodeList<RemoteAccount>()
        pg.from("transaction_tags").delete()
        pg.from("transactions").delete()
        pg.from("tags").delete()
        pg.from("accounts").delete()
        return RemoteCounts(
            transactions = transactions.size,
            tags = tags.size,
            accounts = accounts.size
        )
    }

    private suspend fun reseedAccounts() {
        val now = System.currentTimeMillis()
        val defaults = listOf(
            Triple("Bancolombia", "Bancolombia", ""),
            Triple("Nequi", "Nequi", ""),
            Triple("DAVIbank", "DAVIbank", ""),
            Triple("BBVA", "BBVA", ""),
            Triple("Cash", "Cash", "CASH")
        )
        for ((name, institution, type) in defaults) {
            db.accountDao().insert(
                AccountEntity(
                    name = name,
                    institution = institution,
                    accountType = type,
                    createdAt = now,
                    syncStatus = SyncStatus.PENDING_UPLOAD.name,
                    updatedAt = now
                )
            )
        }
    }
}
