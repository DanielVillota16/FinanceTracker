# DECISIONS.md

Labels: [CONFIRMED] = evidenced in code/history; [INFERRED] = strong reading of code without explicit record.

## Pipeline separation (master plan §6,37) [CONFIRMED]

SMS/notification never create transactions directly; the Source→Parse→Correlate→Candidate→Review→Confirm chain is enforced in code (`IngestSourceMessage`, `ConfirmPendingItem`). Guiding principle: explicit user confirmation over automation.

## Room as source of truth; Supabase as backup [CONFIRMED]

`SyncEngine` only moves official data; app works fully offline; sync failures never roll back local data; session/config problems are distinct no-op states. No service-role key anywhere.

## Deterministic regex parsers, no LLM [CONFIRMED]

Master plan §27 + `TransactionParser` contract. Offline, testable, privacy-preserving. Malformed input → LOW + warnings, never throw, never guess (e.g. `CopAmountParser` returns null on `9,3`).

## Amounts as positive Long pesos [CONFIRMED]

Plan §12; `Transaction` requires `amount > 0`; `CopAmountParser` documents rightmost-separator-is-decimal with fraction dropped. JSON DTOs carry exact integers.

## Sender-ID-is-ground-truth routing [CONFIRMED]

Added after a real misroute (Bancolombia SMS naming Davivienda claimed by `DavibankParser`). `ParserRegistry.parserForSender` runs before text matching; text fallback prefers first-named bank. Commit `92fb822`.

## Purchase correlation vs transfer matching kept separate [CONFIRMED]

`PurchaseCorrelation` (same purchase, both OUTGOING, same suffix, 15 min) and `TransferMatcher` (opposite legs, 60 min, resolved distinct owned accounts) share `AccountResolver` but never interchange results. Confident EXPENSE can never be a transfer leg (would invent transfers); complete TRANSFERs never rematch; merchants ignored for transfers, supporting-only for purchases.

## Confidence = extraction completeness for Bancolombia [INFERRED]

`BancolombiaParser.base()`: UNKNOWN kinds cap at MEDIUM even when fully specified, so ambiguity always surfaces. (A HIGH-for-complete-ambiguous experiment was built and reverted per user preference.)

## Claim-remote-ID-before-write [CONFIRMED]

Added after on-device tagless duplicates (`fbfe8c2`): remote IDs are assigned locally before any network write, so retries upsert the same row. Natural-key adoption (accounts by name+institution+suffix, tags by name) prevents duplicates across reinstalls.

## LWW with local-wins ties; remote deletes never applied [CONFIRMED]

`SyncDecisions`: remote>local→ApplyRemote; pending/error→Push; else Keep. Local deletes replay via tombstones; remote deletions are ignored (documented backup semantics, not two-way sync).

## Institution fallback + no silent defaults [CONFIRMED]

Seeded accounts carry no card suffixes, so suffix-only resolution failed open into wrong defaults (`b870966`). `AccountResolver` tries suffix → single-owned-institution → label, all ownership-gated, ambiguity → null. The add form suppresses first-account defaults on unmatched hints and shows a warning instead.

## Explicit tested migrations, no destructive fallback [CONFIRMED]

Phase 8 replaced `fallbackToDestructiveMigration` with `Migrations` 1→5 + exported schemas + `MigrationChainTest`. Mismatch fails loudly.

## ViewModel message-key i18n [CONFIRMED]

ViewModels emit codes/enums/counts (`AccountFormError`, `TestIngestResult`, `BulkConfirmed`); composables resolve via `stringResource`/`pluralStringResource`. Exception/backend strings stay raw. Reset phrase itself is localized (compared against current-locale phrase).

## supabase-kt 3.2.6 pin [CONFIRMED]

3.8.x ships Kotlin 2.4 metadata unreadable by this project's Kotlin 2.2.10. Ktor OkHttp 3.3.1 engine added after a launch crash (missing engine throws `Error`, so sync catches `Throwable`).

## Test stack: hand fakes + Robolectric SDK 35 + JDK 21 pin [CONFIRMED]

No Hilt/test-Hilt; fakes implement repository interfaces. Robolectric only for DB tests; sandbox pinned to SDK 35 (36 hits untamed internals); unit-test execution pinned to JDK 21 toolchain.

## minSdk 26 [CONFIRMED]

Lowered from 36 for shareability (`afacb15`); in-app locale switch guarded to API 33+ with card hidden below.

## User-managed extra senders over hardcoded-only allowlist [CONFIRMED]

Verified list stays the seed; DataStore extras use identical fail-closed matching; stored locally, never synced.

## Alternatives considered (INFERRED throughout)

Hilt vs manual DI (chose manual — single-user app, tiny graph); destructive migration vs explicit (chose explicit); auto-merge vs review (chose review); two-way sync vs backup-with-tombstones (chose the latter); per-app locale backport vs API-33 guard (chose guard).
