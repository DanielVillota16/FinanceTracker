package doug.financetracker.sync

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import doug.financetracker.data.local.database.FinanceDatabase
import doug.financetracker.data.local.entity.AccountEntity
import doug.financetracker.data.remote.supabase.AuthRepository
import doug.financetracker.data.remote.supabase.SupabaseProvider
import doug.financetracker.data.remote.supabase.SyncEngine
import doug.financetracker.data.repository.RoomTransactionRepository
import doug.financetracker.domain.model.Transaction
import doug.financetracker.domain.model.TransactionType
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LocalBackupTest {
    @Test fun roundTrip() {
        val key = System.getenv("FINANCE_LOCAL_ANON_KEY")
        assumeNotNull(key)
        val port = System.getenv("FINANCE_LOCAL_PORT")?.toInt() ?: 54321
        val provider = SupabaseProvider("http://127.0.0.1:$port", requireNotNull(key)) {
            sessionManager = io.github.jan.supabase.auth.MemorySessionManager()
            codeVerifierCache = io.github.jan.supabase.auth.MemoryCodeVerifierCache()
        }
        val auth = AuthRepository(provider)
        val context = ApplicationProvider.getApplicationContext<Context>()
        fun database() = Room.inMemoryDatabaseBuilder(context, FinanceDatabase::class.java)
            .allowMainThreadQueries().build()
        suspend fun withDatabase(block: suspend (FinanceDatabase) -> Unit) {
            val db = database()
            try { block(db) } finally { db.close() }
        }
        suspend fun sync(db: FinanceDatabase) {
            val engine = SyncEngine(db, provider, auth)
            engine.syncNow()
            val status = engine.status.value
            check(status is SyncEngine.Status.Success && status.errors == 0) { status }
        }
        runBlocking {
            val email = "test-${UUID.randomUUID()}@example.com"
            val password = UUID.randomUUID().toString()
            auth.signUp(email, password)
            auth.signIn(email, password)
            withDatabase { db ->
                val account = db.accountDao().insert(AccountEntity(name = "Test", institution = "Test"))
                val repo = RoomTransactionRepository(db, db.transactionDao(), db.tagDao(), db.accountDao())
                val tags = repo.resolveTagNames(listOf("Synthetic"))
                repo.create(Transaction(type = TransactionType.EXPENSE, amount = 29000,
                    dateTime = 123456789L, sourceAccountId = account, tagIds = tags))
                sync(db)
                sync(db)
                // Simulate a second device editing after this device went offline.
                withDatabase { second ->
                    sync(second)
                    val newer = second.transactionDao().getAllWithTags().single().transaction
                    second.transactionDao().update(newer.copy(amount = 32000,
                        updatedAt = newer.updatedAt + 10, syncStatus = "PENDING_UPDATE"))
                    sync(second)
                }
                val stale = db.transactionDao().getAllWithTags().single().transaction
                db.transactionDao().update(stale.copy(amount = 100,
                    updatedAt = stale.updatedAt + 1, syncStatus = "PENDING_UPDATE"))
                sync(db)
                assertEquals(32000L, db.transactionDao().getAllWithTags().single().transaction.amount)
            }
            withDatabase { restored ->
                sync(restored)
                val row = restored.transactionDao().getAllWithTags().single()
                assertEquals(32000L, row.transaction.amount)
                assertEquals("Synthetic", row.tags.single().name)
                assertEquals("Test", restored.accountDao().getById(row.transaction.sourceAccountId!!)!!.name)
            }
            withDatabase { db ->
                sync(db)
                val repo = RoomTransactionRepository(db, db.transactionDao(), db.tagDao(), db.accountDao())
                val account = db.accountDao().getAll().single().id
                repeat(40) { i ->
                    repo.create(Transaction(type = TransactionType.EXPENSE, amount = 1000L + i,
                        dateTime = 123456789L + i, sourceAccountId = account))
                }
                val engine = SyncEngine(db, provider, auth)
                assertEquals(SyncEngine.Status.SignedOut, engine.syncNow("different-owner"))
                engine.exclusive { assertEquals(SyncEngine.Status.Syncing, engine.syncNow()) }
                val owner = requireNotNull(auth.currentSession()).userId
                val elapsed = kotlin.system.measureTimeMillis {
                    val result = engine.syncNow(owner) as SyncEngine.Status.Success
                    assertEquals(40, result.pushed)
                    assertEquals(0, result.errors)
                }
                println("40 transaction sync: $elapsed ms")
                val repeat = engine.syncNow(owner) as SyncEngine.Status.Success
                assertEquals(0, repeat.pushed)
                assertEquals(0, repeat.errors)
                assertEquals(41, db.transactionDao().count())
            }
            withDatabase { db ->
                sync(db)
                val restored = db.transactionDao().getAllWithTags()
                assertEquals(41, restored.size)
                assertEquals(41, restored.map { it.transaction.remoteId }.distinct().size)
            }
            auth.signOut()
            provider.client?.close()
        }
    }
}
