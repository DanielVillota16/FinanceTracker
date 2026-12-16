package doug.financetracker.data.remote.supabase

import androidx.room.withTransaction
import doug.financetracker.data.local.relation.TransactionWithTags
import doug.financetracker.data.local.database.FinanceDatabase
import doug.financetracker.data.local.entity.AccountEntity
import doug.financetracker.data.local.entity.TagEntity
import doug.financetracker.data.local.entity.TransactionEntity
import doug.financetracker.data.local.entity.TransactionTagCrossRef
import doug.financetracker.domain.model.SyncStatus
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * Offline-first backup sync (Phase 7). Room is the source of truth; this
 * engine only moves official data (accounts, tags, transactions, links) to
 * and from Supabase. Source evidence never leaves the device.
 *
 * Each run: replay tombstones → push pending rows → pull remote rows.
 * Merging is last-write-wins on client-managed updated_at millis with
 * local-wins ties ([SyncDecisions]) — a local edit is never overwritten by
 * stale remote data. Failures are counted and retried next run; local data is
 * never rolled back because the network failed.
 *
 * No-ops (by design): unconfigured builds, signed-out sessions, and remote
 * deletions (local rows are never deleted by a pull).
 */
class SyncEngine(
    private val db: FinanceDatabase,
    private val provider: SupabaseProvider,
    private val auth: AuthRepository
) {
    sealed interface Status {
        data object Idle : Status
        data object NotConfigured : Status
        data object SignedOut : Status
        /** Stored session exists but the server rejects it (expired/revoked). */
        data object SessionExpired : Status
        data object Syncing : Status
        data class Success(
            val pushed: Int,
            val pulled: Int,
            val errors: Int,
            val at: Long,
            /** First per-row failure, so "N errors" is diagnosable. */
            val firstError: String? = null
        ) : Status
        data class Error(val message: String) : Status
    }

    private val _status = MutableStateFlow<Status>(Status.Idle)
    val status: StateFlow<Status> = _status.asStateFlow()

    private val syncLock = Mutex()

    suspend fun <T> exclusive(block: suspend () -> T): T = syncLock.withLock { block() }

    suspend fun syncNow(expectedUser: String? = null): Status {
        if (!syncLock.tryLock()) return Status.Syncing
        _status.value = Status.Syncing
        try {
            try {
                _status.value = run(expectedUser)
            } catch (e: CancellationException) {
                _status.value = Status.Idle
                throw e
            } catch (e: Throwable) {
                // Throwable, not Exception: backend init failures (e.g. a missing
                // HTTP engine) surface as Errors, and sync must never crash the app.
                _status.value = Status.Error(e.message ?: "Sync failed.")
            }
            return _status.value
        } finally {
            syncLock.unlock()
        }
    }

    private suspend fun run(expectedUser: String?): Status {
        val client = provider.client ?: return Status.NotConfigured
        client.auth.awaitInitialization()
        val session = auth.currentSession() ?: return Status.SignedOut
        if (expectedUser != null && session.userId != expectedUser) return Status.SignedOut
        // A stored session can be dead (expired/revoked) while still present
        // locally. Reads then silently return [] under RLS while every write
        // fails — surfacing as cryptic "0 pushed, 0 pulled, N errors". Fail
        // fast with an actionable state instead.
        try {
            client.auth.retrieveUserForCurrentSession()
        } catch (e: io.github.jan.supabase.exceptions.RestException) {
            if (e.statusCode != 401) throw e
            return Status.SessionExpired
        }
        val pg = client.postgrest
        var pushed = 0
        var pulled = 0
        var errors = 0
        var firstError: String? = null

        suspend fun attempt(block: suspend () -> Unit) {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (firstError == null) firstError = e.message ?: e.toString()
                errors++
            }
        }

        // 1. Replay local deletes (works offline: tombstones wait for a run).
        for (tombstone in db.syncTombstoneDao().getAll()) {
            attempt {
                pg.from(tombstone.tableName).delete {
                    filter { eq("id", tombstone.remoteId) }
                }
                db.syncTombstoneDao().delete(tombstone.id)
                pushed++
            }
        }

        // 2. Push accounts. The remote id is claimed LOCALLY before any
        // network write (adopting an existing remote row by natural key, else
        // a fresh UUID), so a retry after a partial failure upserts the same
        // row instead of orphaning a duplicate the next pull would copy back
        // (observed bug: tagless duplicates differing only in tags).
        for (entity in db.accountDao().getAll()) {
            if (entity.syncStatus == SyncStatus.SYNCED.name) continue
            attempt {
                var row = entity
                var remoteId = row.remoteId
                if (remoteId == null) {
                    remoteId = findRemoteAccount(pg, row)?.id
                        ?: UUID.randomUUID().toString()
                    row = row.copy(remoteId = remoteId)
                    db.withTransaction {
                        check(db.accountDao().getById(entity.id) == entity) { "Account changed during sync" }
                        db.accountDao().update(row)
                    }
                }
                if (!pg.save("accounts", toRemote(row, remoteId))) return@attempt
                db.withTransaction {
                    if (db.accountDao().getById(row.id) == row) {
                        db.accountDao().update(row.copy(syncStatus = SyncStatus.SYNCED.name))
                    }
                }
                pushed++
            }
        }

        // 3. Push tags (same claim-before-write; natural key is the name).
        for (entity in db.tagDao().getAll()) {
            if (entity.syncStatus == SyncStatus.SYNCED.name) continue
            attempt {
                var row = entity
                var remoteId = row.remoteId
                if (remoteId == null) {
                    remoteId = findRemoteTag(pg, row.name)?.id
                        ?: UUID.randomUUID().toString()
                    row = row.copy(remoteId = remoteId)
                    db.withTransaction {
                        check(db.tagDao().getById(entity.id) == entity) { "Tag changed during sync" }
                        db.tagDao().update(row)
                    }
                }
                if (!pg.save("tags", toRemote(row, remoteId))) return@attempt
                db.withTransaction {
                    if (db.tagDao().getById(row.id) == row) {
                        db.tagDao().update(row.copy(syncStatus = SyncStatus.SYNCED.name))
                    }
                }
                pushed++
            }
        }

        // 4. Push transactions + their links. Same claim-before-write rule:
        // transactions have no natural key, so the stable local id is the
        // only thing standing between a partial failure and a duplicate.
        val transactions = db.transactionDao().getAllWithTags()
        // At most four independent writes in flight. Settle the batch before
        // pulling and aggregate results on the caller to avoid racing counters.
        val dirty = transactions.filter { it.transaction.syncStatus != SyncStatus.SYNCED.name }
        for (batch in dirty.chunked(4)) {
            val results = coroutineScope {
                batch.map { row ->
                    async {
                        runCatching { pushTransaction(pg, row) }
                            .onFailure { if (it is CancellationException || it !is Exception) throw it }
                    }
                }.awaitAll()
            }
            for (result in results) {
                attempt { if (result.getOrThrow()) pushed++ }
            }
        }

        // 5. Pull accounts.
        val remoteAccounts = pg.pages<RemoteAccount>("accounts") { it.id }
        for (remote in remoteAccounts) {
            attempt {
                db.withTransaction {
                    if (db.syncTombstoneDao().contains("accounts", remote.id)) return@withTransaction
                    val local = db.accountDao().getByRemoteId(remote.id)
                        ?: adoptAccount(remote)
                        ?: run {
                            db.accountDao().insert(fromRemote(remote))
                            pulled++
                            return@withTransaction
                        }
                    when (
                        SyncDecisions.decide(
                            local.updatedAt, statusOf(local.syncStatus), remote.updatedAtMs
                        )
                    ) {
                        SyncDecisions.Row.Push -> Unit // push phase owns pending rows
                        SyncDecisions.Row.ApplyRemote -> {
                            db.accountDao().update(applyRemote(local, remote))
                            pulled++
                        }
                        SyncDecisions.Row.Keep -> Unit
                    }
                }
            }
        }

        // 6. Pull tags.
        val remoteTags = pg.pages<RemoteTag>("tags") { it.id }
        for (remote in remoteTags) {
            attempt {
                db.withTransaction {
                    if (db.syncTombstoneDao().contains("tags", remote.id)) return@withTransaction
                    val local = db.tagDao().getByRemoteId(remote.id)
                        ?: adoptTag(remote)
                        ?: run {
                            db.tagDao().insert(fromRemote(remote))
                            pulled++
                            return@withTransaction
                        }
                    when (
                        SyncDecisions.decide(
                            local.updatedAt, statusOf(local.syncStatus), remote.updatedAtMs
                        )
                    ) {
                        SyncDecisions.Row.Push -> Unit
                        SyncDecisions.Row.ApplyRemote -> {
                            db.tagDao().update(applyRemote(local, remote))
                            pulled++
                        }
                        SyncDecisions.Row.Keep -> Unit
                    }
                }
            }
        }

        // Fetch each transaction and its links in the same database snapshot.
        val remoteTransactions = pg.pages<RemoteTransaction>(
            "transactions", Columns.raw("*,transaction_tags(transaction_id,tag_id)")
        ) { it.id }
        for (remote in remoteTransactions) {
            attempt {
                db.withTransaction {
                    if (db.syncTombstoneDao().contains("transactions", remote.id)) return@withTransaction
                    val local = db.transactionDao().getByRemoteId(remote.id)
                    if (local == null) {
                        val localId = insertRemoteTransaction(remote, remote.links)
                        if (localId != null) pulled++
                        return@withTransaction
                    }
                    when (
                        SyncDecisions.decide(
                            local.updatedAt, statusOf(local.syncStatus), remote.updatedAtMs
                        )
                    ) {
                        SyncDecisions.Row.Push -> Unit
                        SyncDecisions.Row.ApplyRemote -> {
                            applyRemoteTransaction(local, remote, remote.links)
                            pulled++
                        }
                        SyncDecisions.Row.Keep -> Unit
                    }
                }
            }
        }

        return Status.Success(pushed, pulled, errors, System.currentTimeMillis(), firstError)
    }

    private suspend fun pushTransaction(pg: Postgrest, row: TransactionWithTags): Boolean {
        var entity = row.transaction
        if (entity.remoteId == null) {
            entity = entity.copy(remoteId = UUID.randomUUID().toString())
            db.withTransaction {
                check(db.transactionDao().getById(entity.id) == row.transaction) { "Transaction changed during sync" }
                db.transactionDao().update(entity)
            }
        }
        val remoteId = entity.remoteId!!
        val sourceRemote = entity.sourceAccountId?.let { localId ->
            db.accountDao().getById(localId)?.remoteId
                ?: throw IllegalStateException("Source account not synced yet")
        }
        val destRemote = entity.destinationAccountId?.let { localId ->
            db.accountDao().getById(localId)?.remoteId
                ?: throw IllegalStateException("Destination account not synced yet")
        }
        val tagIds = row.tags.map { tag ->
            requireNotNull(db.tagDao().getById(tag.id)?.remoteId) { "Tag not synced yet" }
        }
        if (!pg.save("transactions", toRemote(entity, remoteId, sourceRemote, destRemote), tagIds)) {
            return false // A newer server row won. Pull it below.
        }
        db.withTransaction {
            if (db.transactionDao().getById(entity.id) == entity) {
                db.transactionDao().update(entity.copy(syncStatus = SyncStatus.SYNCED.name))
            }
        }
        return true
    }

    // Natural-key lookups ---------------------------------------------------

    private suspend fun findRemoteAccount(
        pg: io.github.jan.supabase.postgrest.Postgrest,
        entity: AccountEntity
    ): RemoteAccount? = pg.from("accounts").select {
        filter {
            eq("name", entity.name)
            eq("institution", entity.institution)
            eq("identifier_suffix", entity.identifierSuffix)
        }
    }.decodeList<RemoteAccount>().firstOrNull()

    private suspend fun findRemoteTag(
        pg: io.github.jan.supabase.postgrest.Postgrest,
        name: String
    ): RemoteTag? = pg.from("tags").select {
        filter { eq("name", name) }
    }.decodeList<RemoteTag>().firstOrNull()

    /** Adopt a same-named local-only row instead of duplicating it. */
    private suspend fun adoptAccount(remote: RemoteAccount): AccountEntity? {
        val clash = db.accountDao().getAll().firstOrNull {
            it.remoteId == null && it.name == remote.name &&
                it.institution == remote.institution &&
                it.identifierSuffix == remote.identifierSuffix
        } ?: return null
        val adopted = applyRemote(clash, remote)
        db.accountDao().update(adopted)
        return adopted
    }

    private suspend fun adoptTag(remote: RemoteTag): TagEntity? {
        val clash = db.tagDao().getByName(remote.name)?.takeIf { it.remoteId == null }
            ?: return null
        val adopted = applyRemote(clash, remote)
        db.tagDao().update(adopted)
        return adopted
    }

    // Remote application ----------------------------------------------------

    private suspend fun insertRemoteTransaction(
        remote: RemoteTransaction,
        links: List<RemoteTransactionTag>
    ): Long? {
        val sourceLocal = remote.sourceAccountId?.let { db.accountDao().getByRemoteId(it)?.id }
        val destLocal = remote.destinationAccountId?.let { db.accountDao().getByRemoteId(it)?.id }
        // Referenced accounts must exist locally first; they are pulled before
        // transactions, so a miss means partial data — skip, retry next run.
        if (remote.sourceAccountId != null && sourceLocal == null) error("Missing source account")
        if (remote.destinationAccountId != null && destLocal == null) error("Missing destination account")
        var localId = 0L
        db.withTransaction {
            localId = db.transactionDao().insert(
                fromRemote(remote, sourceLocal, destLocal)
            )
            linkRemoteTags(localId, links)
        }
        return localId
    }

    private suspend fun applyRemoteTransaction(
        local: TransactionEntity,
        remote: RemoteTransaction,
        links: List<RemoteTransactionTag>
    ) {
        val sourceLocal = remote.sourceAccountId?.let { db.accountDao().getByRemoteId(it)?.id }
        val destLocal = remote.destinationAccountId?.let { db.accountDao().getByRemoteId(it)?.id }
        if (remote.sourceAccountId != null && sourceLocal == null) error("Missing source account")
        if (remote.destinationAccountId != null && destLocal == null) error("Missing destination account")
        db.withTransaction {
            db.transactionDao().update(applyRemote(local, remote, sourceLocal, destLocal))
            db.tagDao().unlinkAll(local.id)
            linkRemoteTags(local.id, links)
        }
    }

    private suspend fun linkRemoteTags(localTxId: Long, links: List<RemoteTransactionTag>) {
        for (link in links) {
            val localTagId = db.tagDao().getByRemoteId(link.tagId)?.id ?: error("Remote tag is missing")
            db.tagDao().linkTag(TransactionTagCrossRef(localTxId, localTagId))
        }
    }

    // Mappings ---------------------------------------------------------------

    private fun toRemote(e: AccountEntity, remoteId: String) = RemoteAccount(
        id = remoteId, name = e.name, institution = e.institution,
        accountType = e.accountType, identifierSuffix = e.identifierSuffix,
        isOwnedByUser = e.isOwnedByUser, createdAtMs = e.createdAt, updatedAtMs = e.updatedAt
    )

    private fun toRemote(e: TagEntity, remoteId: String) = RemoteTag(
        id = remoteId, name = e.name, createdAtMs = e.createdAt, updatedAtMs = e.updatedAt
    )

    private fun toRemote(
        e: TransactionEntity,
        remoteId: String,
        sourceRemote: String?,
        destRemote: String?
    ) = RemoteTransaction(
        id = remoteId, type = e.type, amount = e.amount, dateTimeMs = e.dateTime,
        description = e.description, counterparty = e.counterparty,
        sourceAccountId = sourceRemote, destinationAccountId = destRemote,
        createdAtMs = e.createdAt, updatedAtMs = e.updatedAt
    )

    private fun fromRemote(r: RemoteAccount) = AccountEntity(
        name = r.name, institution = r.institution, accountType = r.accountType,
        identifierSuffix = r.identifierSuffix, isOwnedByUser = r.isOwnedByUser,
        createdAt = r.createdAtMs, remoteId = r.id,
        syncStatus = SyncStatus.SYNCED.name, updatedAt = r.updatedAtMs
    )

    private fun applyRemote(local: AccountEntity, r: RemoteAccount) = local.copy(
        name = r.name, institution = r.institution, accountType = r.accountType,
        identifierSuffix = r.identifierSuffix, isOwnedByUser = r.isOwnedByUser,
        remoteId = r.id, syncStatus = SyncStatus.SYNCED.name, updatedAt = r.updatedAtMs
    )

    private fun fromRemote(r: RemoteTag) = TagEntity(
        name = r.name, createdAt = r.createdAtMs, remoteId = r.id,
        syncStatus = SyncStatus.SYNCED.name, updatedAt = r.updatedAtMs
    )

    private fun applyRemote(local: TagEntity, r: RemoteTag) = local.copy(
        name = r.name, remoteId = r.id,
        syncStatus = SyncStatus.SYNCED.name, updatedAt = r.updatedAtMs
    )

    private fun fromRemote(
        r: RemoteTransaction,
        sourceLocal: Long?,
        destLocal: Long?
    ) = TransactionEntity(
        type = r.type, amount = r.amount, dateTime = r.dateTimeMs,
        description = r.description, counterparty = r.counterparty,
        sourceAccountId = sourceLocal, destinationAccountId = destLocal,
        syncStatus = SyncStatus.SYNCED.name, remoteId = r.id,
        createdAt = r.createdAtMs, updatedAt = r.updatedAtMs
    )

    private fun applyRemote(
        local: TransactionEntity,
        r: RemoteTransaction,
        sourceLocal: Long?,
        destLocal: Long?
    ) = local.copy(
        type = r.type, amount = r.amount, dateTime = r.dateTimeMs,
        description = r.description, counterparty = r.counterparty,
        sourceAccountId = sourceLocal, destinationAccountId = destLocal,
        syncStatus = SyncStatus.SYNCED.name, remoteId = r.id, updatedAt = r.updatedAtMs
    )

    private fun statusOf(value: String): SyncStatus =
        runCatching { SyncStatus.valueOf(value) }.getOrDefault(SyncStatus.ERROR)
}

private suspend inline fun <reified T : Any> Postgrest.save(
    kind: String, payload: T, tagIds: List<String> = emptyList()
): Boolean = rpc("save_finance_row", buildJsonObject {
    put("kind", kind)
    put("payload", Json.encodeToJsonElement(payload))
    put("tag_ids", Json.encodeToJsonElement(tagIds))
}).decodeAs<Boolean>()

private suspend inline fun <reified T : Any> Postgrest.pages(
    table: String, columns: Columns = Columns.ALL, noinline id: (T) -> String
): List<T> = collectPages(id) { after ->
    from(table).select(columns) {
        if (after != null) filter { gt("id", after) }
        order("id", Order.ASCENDING)
        limit(250)
    }.decodeList<T>()
}

// A server may cap responses below our requested size. Only an empty page ends the scan.
internal suspend fun <T> collectPages(
    id: (T) -> String, fetch: suspend (String?) -> List<T>
): List<T> = buildList {
    var cursor: String? = null
    while (true) {
        val page = fetch(cursor)
        if (page.isEmpty()) break
        for (row in page) {
            val next = id(row)
            check(cursor == null || next > cursor) { "Unordered sync results" }
            add(row)
            cursor = next
        }
    }
}
