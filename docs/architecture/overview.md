# Overview

## Layers

```text
UI (Compose screens + ViewModels)
  ↓ use cases / repository interfaces
domain/model|parser|correlation|usecase|repository  (business logic, with Room transaction boundaries in ingestion)
  ↓
data/repository (Room-backed) · data/local · data/remote/supabase
  ↓
Room (source of truth) · Supabase (opt-in backup)
```

`service/` forwarders sit outside the layers: they capture Android events and call `IngestSourceMessage`, with separate services for badge updates and scheduled backup.

## Entry points & DI

- [FinanceTrackerApp](../../app/src/main/java/doug/financetracker/FinanceTrackerApp.kt) builds `AppContainer` and calls `applyStoredAppLanguage`.
- `AppContainer` is manual DI (no Hilt): single `FinanceDatabase.get(app)`, `Room*Repository`, `SupabaseProvider`, `AuthRepository`, `SyncEngine`, `ResetManager`, `SmsSenderSettings`, `AppSettings`, plus use cases (`Observe/Create/Update/DeleteTransaction`, `ResolveTagNames`, `IngestSourceMessage(db)`, `ConfirmPendingItem`).
- UI gets the container via `appContainer(ctx)` and `vmFactory` (`ui/UiHelpers.kt`).
- [MainActivity](../../app/src/main/java/doug/financetracker/MainActivity.kt): `NavigationSuiteScaffold` + inner `Scaffold(snackbar)` + `NavHost(start=transactions)`. Best-effort `syncEngine.syncNow()` in `LaunchedEffect`, exceptions swallowed. Routes in `ui/navigation/Routes.kt`; check route definitions for voice, pending and edit arguments.

## Domain: models

`domain/model/`: `Transaction` (id, type, positive `Long` amount, dateTime, description, counterparty, source/destinationAccountId, tagIds, syncStatus, remoteId), `TransactionType{EXPENSE,INCOME,TRANSFER}`, `Account` (+`displayLabel`, `defaults()` seed list, `isOwnedByUser`), `Tag` (+`normalizedName`), `Money` (`formatCop` es-CO, `totalsOf` excludes transfers), `SourceEvent` (sourceType SMS|NOTIFICATION, identifier, receivedAt/eventTime, rawContent, fingerprint, parsedStatus), `PendingItem`, `PendingCandidate` (members, primary, suggestedKind, `isCorrelated`, `headlineConfidence` = min, `counterparties`), `SyncStatus`, `TransactionDetails`.

## Domain: parsers

Contract `domain/parser/TransactionParser.kt`: `TransactionParser{institution, canHandle, parse}`, `ParsedTransaction` (amountPesos, direction, kind + possibleKinds, institution, hints, counterparty, timestampMillis, reference, confidence, warnings), `AccountHint(lastDigits,label,isCash+CASH)`.
Implementations: `BancolombiaParser`, `NequiParser`, `DavibankParser`, `NequiNotificationParser, GoogleWalletParser : NotificationParser`, `BbvaParser : NotificationParser`. `NotificationParser` adds `matchesPackage`. Helpers: `ParserUtils` (timestamp with 2-digit-year → 2000+yy, suffix `\*(\d{3,})`, counterparty cleaning), `CopAmountParser` (rightmost-separator-is-decimal, thousands vs 2-digit decimals, malformed → null).
Routing: `ParserRegistry.parse(raw, sender?)` — `parserForSender` (sender ID ground truth; exact `85540` → Bancolombia) else `parserFor` (first-named bank wins, then Nequi>Davi>Bancolombia order). `NotificationParserRegistry` is package-based and fully separate.

## Domain: correlation

Pure `object` scorers in `domain/correlation/`: `PurchaseCorrelation` (same amount + purchase-compatible kinds + both OUTGOING + ≤15 min + same card suffix; merchant similarity supporting only), `TransferMatcher` (same amount + opposite directions + UNKNOWN-transfer legs + ≤60 min + two distinct owned resolved accounts; merchants ignored), `CandidateMerger` (first correlated join, else new; no transitive chaining), `AccountResolver` (suffix → single-owned-institution → label; all require ownership).

## Use cases

`domain/usecase/`: `IngestSourceMessage(db)` — fingerprint check → parse (sender-aware for SMS, package-first for notifications) → `withTransaction` insert `SourceEventEntity` (`insertIgnore`, `-1` = race-won duplicate) → create/find `PendingReview` → `correlate` (strict Nequi pair else purchase join else transfer join on solo candidates with `markTransfer`, else new candidate). `ConfirmPendingItem` — transfer candidates via `confirmTransfer` (both legs → one TRANSFER), else single-snapshot with `AmbiguousKind`/`NeedsAccountSelection` fallthrough to the edit form. `TransactionUseCases.kt` — thin observe/create/update/delete/resolve wrappers.

## Data layer

- Room `FinanceDatabase` v5, 8 entities, `exportSchema=true`, schemas in `app/schemas/`, explicit `Migrations.ALL` (1→5), no destructive fallback, `SeedCallback` inserts 5 default accounts in the creation transaction.
- DAOs: `AccountDao`, `TransactionDao` (+`TransactionWithTags` relation), `TagDao`, `SourceEventDao` (`insertIgnore`), `PendingReviewDao` (+`PendingReviewWithSource`, candidate link/confirm/dismiss batch queries), `TransactionCandidateDao` (`markTransfer`), `SyncTombstoneDao`.
- Mappers: `Mappers.kt` (account/tx/tag, tolerant `SyncStatus` fallback), `PendingMappers.kt` (U+001F-joined lists, hint mapping).
- Preferences (DataStore, never synced): `AppSettings` (chart, category icons, language, `LocaleManager` API 33+), `SmsSenderSettings` (extra_sms_senders set).
- Repositories `data/repository/`: `RoomTransactionRepository` (combine flows, PENDING_UPLOAD/UPDATE marking, tombstone-on-delete, transfer validation), `RoomAccountRepository`, `RoomTagRepository`, `RoomPendingReviewRepository` (candidate grouping, whole-candidate confirm), `RoomSourceEventRepository` (getById only).

## Remote

`data/remote/supabase/`: `SupabaseProvider` (BuildConfig URL/key, base URL strip, null when unconfigured), `AuthRepository` (email signUp/signIn/signOut, session flows), `RemoteModels` (snake_case DTOs, client UUIDs, no evidence types), `SyncDecisions` (remote>local→ApplyRemote, pending/error→Push, else Keep), `SyncEngine` (tombstones → push with claim-before-write + natural-key adoption + conditional atomic link rewrite → paginated pull with adoption; per-row error isolation; `SessionExpired` guard via `retrieveUserForCurrentSession`; remote deletes never applied), `ResetManager` (phrase gate, local wipe+reseed+signout, optional remote wipe FK-order first).
See the [ordered SQL migrations](../../supabase/migrations) for the conditional save RPC and initial schema — uuid PKs, `owner_id DEFAULT auth.uid()`, owner-only RLS (links via EXISTS on both ends), `tags UNIQUE(owner_id,name)`.

## Services (thin forwarders)

- `service/sms/SmsReceiver`: `SMS_RECEIVED` → multipart join → container → verified-list check then DataStore extras → `ingestSourceMessage("SMS",…)` on IO via `goAsync`; never crashes delivery.
- `service/sms/SmsHistoryImporter`: `READ_SMS`-gated inbox query (`ADDRESS,BODY,DATE_SENT,DATE` ASC, optional since), pure `importRows` tally loop, same pipeline (idempotent).
- `service/sms/SupportedSmsSenders`: markers substring + exact `85540` + user extras; fail-closed.
- `service/notification/FinanceNotificationListener`: monitored-package + skip `FLAG_ONGOING_EVENT` → title+(bigText?:text) → ingest `("NOTIFICATION",pkg,body,postTime)`.
- `service/notification/MonitoredPackages` (Wallet + Nequi + `co.com.bbva.mb` + registry fallback), `NotificationAccess` (listener-enabled check, settings intent).

## UI

- `transactions/`: `TransactionsViewModel` combines details+tags+4 filters; `TransactionsScreen` the Home list, Menta chart choice, filter controls and floating Add action.
- `pending/`: `PendingViewModel` (candidates flow, select set, bulk confirm with confirmed/needsReview/failed counts → `BulkConfirmed`/`BulkDismissed` events, `OpenEdit` fallback); `PendingScreen` cards with chips, warnings, expandable raw evidence, `FlowRow` actions.
- `addtransaction/`: edit vs pending-prefill modes; `AccountResolver`-based prefill; `suppressAccountDefault` + `unmatchedHints` (no silent wrong defaults); validation codes (`AccountFormError`); `imePadding`, Next/Done actions.
- `settings/`: `LazyColumn` cards (accounts, tags, about, notifications, SMS incl. live-vs-import status, extras, auth, sync-if-signed-in, language-if-API33, danger zone, test ingest, add-account dialog); `ON_RESUME` permission refresh; VM holds data states, screen resolves all strings.
- `components/TransactionRow`, `util/Format.kt` (locale-aware display, UTC-midnight form-date contract, amount parsing), `ui/theme/`.
