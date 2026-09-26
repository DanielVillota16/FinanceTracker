package doug.financetracker.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import doug.financetracker.data.local.database.FinanceDatabase
import doug.financetracker.data.local.entity.SourceEventEntity
import doug.financetracker.data.local.entity.TagEntity
import doug.financetracker.data.local.entity.TransactionEntity
import doug.financetracker.data.remote.supabase.AuthRepository
import doug.financetracker.data.remote.supabase.ResetManager
import doug.financetracker.data.remote.supabase.SupabaseProvider
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Local wipe against a real database: everything goes, the 5 default
 * accounts come back reseeded, and counts reflect the wipe.
 */
// SDK 35: highest sandbox Robolectric 4.17 runs reliably in this
// environment (the 36 sandbox hits untamed framework internals).
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ResetWipeTest {

    private lateinit var db: FinanceDatabase

    @After
    fun teardown() {
        if (::db.isInitialized) db.close()
    }

    @Test
    fun `wipe clears everything and reseeds defaults`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, FinanceDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val reset = ResetManager(db, SupabaseProvider(), AuthRepository(SupabaseProvider()))

        db.transactionDao().insert(
            TransactionEntity(
                type = "EXPENSE", amount = 1_000L, dateTime = 1_000L,
                syncStatus = "SYNCED", remoteId = "remote-1"
            )
        )
        db.tagDao().insert(TagEntity(name = "comida"))
        db.sourceEventDao().insertIgnore(
            SourceEventEntity(
                sourceType = "SMS", sourceIdentifier = "Bancolombia",
                rawContent = "raw", fingerprint = "fp-1", parsedStatus = "PARSED"
            )
        )

        val before = reset.localCounts()
        assertEquals(1, before.transactions)
        assertEquals(1, before.sourceEvents)
        assertEquals(1, before.tags)

        reset.wipeLocalData()

        val after = reset.localCounts()
        assertEquals(0, after.transactions)
        assertEquals(0, after.sourceEvents)
        assertEquals(0, after.candidates)
        assertEquals(0, after.tags)
        val accounts = db.accountDao().getAll()
        assertEquals(5, accounts.size)
        assertEquals(
            setOf("Bancolombia", "Nequi", "DAVIbank", "BBVA", "Cash"),
            accounts.map { it.name }.toSet()
        )
    }
}
