# Data model

## Local (Room `finance_tracker.db`, v5, 8 entities)

All entities in `data/local/entity/`, DAOs in `data/local/dao/`, migrations in
[Migrations](../../app/src/main/java/doug/financetracker/data/local/database/Migrations.kt), schema export in [app/schemas](../../app/schemas). Follow the [migration workflow](../../.agents/workflows/database-migration.md).

### accounts

`AccountEntity(id auto, name, institution, accountType, identifierSuffix, isOwnedByUser, createdAt, remoteId?, syncStatus, updatedAt)`. No unique constraint (duplicates prevented by adoption logic in sync, not schema). Seeded with 5 defaults (Bancolombia, Nequi, DAVIbank, BBVA, Cash/CASH) on first create.
Sync metadata added in v4→5 migration (backfilled `updatedAt = createdAt`).

### transactions

`TransactionEntity(id auto, type EXPENSE|INCOME|TRANSFER, amount Long>0, dateTime millis, description, counterparty, sourceAccountId→accounts SET_NULL, destinationAccountId→accounts SET_NULL, syncStatus, remoteId?, createdAt, updatedAt)`. Indices: dateTime, type, sourceAccountId, destinationAccountId.
Domain validation (`RoomTransactionRepository.validate`): TRANSFER needs both distinct accounts; EXPENSE needs source; INCOME needs destination.

### tags / transaction_tags

`TagEntity(id auto, name UNIQUE index, createdAt, remoteId?, syncStatus, updatedAt)`. Name lookup is `COLLATE NOCASE`. `TransactionTagCrossRef(transactionId, tagId)` composite PK, both FK `CASCADE`. Displayed with `#` prefix (UI only).

### source_events (local-only)

`SourceEventEntity(id auto, sourceType, sourceIdentifier, receivedAt, eventTime?, rawContent, fingerprint UNIQUE, parsedStatus RECEIVED|PARSED|UNSUPPORTED)`. Indices: fingerprint (unique), receivedAt. Inserted via `insertIgnore` (`-1` = duplicate/race). Retained until explicit data reset, never synced — no DTO exists for it.

### pending_reviews (local-only)

`PendingReviewEntity(id auto, sourceEventId→source_events CASCADE, candidateId? NO FK BY DESIGN, amount?, direction?, kind, possibleKinds U+001F-joined, source/dest hint digits+label+cash flag, counterparty?, eventTime?, reference?, confidence, warnings U+001F-joined, status PENDING|CONFIRMED|DISMISSED, linkedTransactionId?, createdAt, updatedAt)`. Indices: sourceEventId, status, candidateId. Rows are never deleted on merge/confirm/dismiss — only status-linked.

### transaction_candidates (local-only)

`TransactionCandidateEntity(id auto, status, linkedTransactionId?, suggestedKind? TRANSFER|null, createdAt, updatedAt)`. Index: status. `suggestedKind=TRANSFER` marks a transfer-matched pair; null = purchase/default grouping.

### sync_tombstones (local-only)

`SyncTombstoneEntity(id auto, tableName accounts|tags|transactions, remoteId, createdAt)`. Written on every official-data delete that had a `remoteId`; replayed then deleted by sync. Dies with a local wipe (references a wiped world).

## Data movement

- Capture: receiver/listener/importer → `SourceEventEntity` (fingerprint UNIQUE enforces idempotency at the DB level).
- Interpret: parser output stored as `PendingReviewEntity` columns (queryable, not a blob) + `candidateId` link set by `correlate` inside the same transaction.
- Confirm: `transactions.create` → `confirmCandidateMembers` links all member reviews to the new tx id; candidate marked CONFIRMED. Dismiss marks reviews + candidate DISMISSED. Evidence rows stay.
- Sync: dirty rows (`syncStatus != SYNCED`) push via the conditional save_finance_row RPC after claiming a stable `remoteId` locally; pulls insert new or `ApplyRemote` overwrites; tombstones replay deletes remotely.

## Remote (Supabase Postgres)

Migration: `supabase/migrations/20260925000000_finance_tracker_sync.sql`. Tables: `accounts`, `tags` (`UNIQUE(owner_id,name)`), `transactions` (`CHECK type`, `CHECK amount>0`, account FKs `SET NULL`), `transaction_tags` (composite PK, both `CASCADE`, no `owner_id`). Except for the link table, rows carry `owner_id uuid DEFAULT auth.uid() REFERENCES auth.users CASCADE` + `created_at_ms/updated_at_ms` (client-managed millis, LWW conflict key). RLS enabled: one `FOR ALL USING/WITH CHECK (auth.uid()=owner_id)` policy per table; links gated via `EXISTS` on both ends' ownership. Indices: `owner_id`, `(owner_id, date_time_ms DESC)`. No columns for raw content anywhere by design.

The subsequent `20261216000000_atomic_backup.sql` migration adds the conditional save RPC. It applies a transaction and its links together.

## Keys, indexes, constraints summary

- Local uniqueness: `source_events.fingerprint`, `tags.name`; remote: `tags(owner_id,name)`, all remote PKs are client UUIDs.
- Local FKs: tx→accounts `SET NULL` (deleting an account must not delete history); links and reviews `CASCADE` (evidence lifecycle bound to parents).
- `candidateId` deliberately has NO FK: evidence must survive candidate-row deletion.
