> Historical design only. Start at [AGENTS.md](../../AGENTS.md) for current instructions.

# PROJECT_CONTEXT.md — FinanceTracker entry point

## Purpose

Private, sideloaded Android app for one user to record income/expenses precisely
in COP, with automatic transaction detection from Colombian bank SMS
(Bancolombia sender `85540`, Nequi, Davivienda/Daviplata) and app notifications
(Google Wallet `com.google.android.apps.walletnfcrel`, BBVA Colombia
`co.com.bbva.mb`). See `.agents/master-prompt.md` for the original plan of record.

## Functional requirements (implemented)

- Manual CRUD for EXPENSE / INCOME / TRANSFER, with tags, search, type/date/tag filters.
- Automatic ingestion of supported SMS + notifications into a Pending Review queue.
- Review: confirm (one-tap when unambiguous), edit (prefilled form), dismiss; bulk select/confirm/dismiss; source evidence always viewable and retained.
- Source-agnostic purchase correlation (e.g. Bancolombia SMS + Wallet notification → one expense) and transfer matching (outgoing + incoming → one transfer).
- Historical SMS import (7/30/90 days/All), idempotent; user-extensible sender allowlist.
- Opt-in Supabase backup/sync of official data only; in-app reset with type-to-confirm.
- EN + ES UI with per-app language setting (system default supported).

## Non-functional requirements

- Offline-first: fully usable without network; Room is the source of truth.
- Correctness over automation: uncertain detections stay in review; weak correlation evidence never merges.
- Privacy: raw financial messages never leave the device, never logged, never synced; publishable Supabase key only; RLS owner-scoped.
- Deterministic parsing: regex only, no LLM/network; exact `Long` pesos, no floats.
- Large-font robustness (Samsung Easy Mode): single scrolling lists, wrapping/horizontally-scrolling chip and button rows.

## Architecture (summary)

```text
SMS / Notification (service/ forwarders)
  → SourceEvent (fingerprinted, idempotent)
  → Parser → ParsedTransaction (confidence + warnings)
  → PurchaseCorrelation / TransferMatcher → TransactionCandidate (1..n events)
  → Pending Review → user confirms
  → Transaction (Room, source of truth) → SyncEngine → Supabase (opt-in)
```

Details: `ARCHITECTURE.md`. Data shapes: `DATA_MODEL.md`. Flows: `WORKFLOWS.md`.

## Stack

Kotlin 2.2.10 · Compose Material 3 · Room 2.8.4 (KSP) · Navigation Compose ·
Coroutines · DataStore Preferences · supabase-kt 3.2.6 (Auth, PostgREST, OkHttp
3.3.1 engine) · kotlinx.serialization · JUnit4 + coroutines-test + Robolectric
4.17. minSdk 26, target/compile 37, AGP 9.4.1.

## Constraints

- Secrets in gitignored `local.properties` (`SUPABASE_URL/KEY`, `RELEASE_*`);
  release keystore `finance-tracker-release.keystore` gitignored, no backup automation.
- supabase-kt pinned to 3.2.6: 3.8.x ships Kotlin 2.4 metadata, unreadable by this
  project's Kotlin 2.2.10 compiler.
- Unit tests run on pinned JDK 21 toolchain; Robolectric sandbox pinned to SDK 35
  (the 36 sandbox hits untamed framework internals).
- `values-es/strings.xml` must keep name + format-arg parity with EN (reset phrase
  itself is localized).

## Implementation status

All 8 master-plan phases are implemented (manual CRUD, review pipeline, parsers,
notifications, SMS, matching, sync, hardening) plus later additions (real-fixture
parsers, correlation candidates, i18n, reset, release config). ~150 unit tests
pass. See `CURRENT_STATUS.md` for completed vs. known gaps.

## Key decisions (see DECISIONS.md)

Sender-ID-is-ground-truth routing; purchase correlation and transfer matching kept
semantically separate; claim-remote-ID-before-write to prevent sync duplicates;
institution fallback in account resolution; destructive Room migration removed in
favor of explicit tested migrations; ViewModel message-key pattern for i18n.

## What a new agent must understand first

1. Read `AGENTS.md` invariants — especially the pipeline, transfer semantics, and
   sync scope.
2. Amounts: `Long` pesos, positive; `CopAmountParser` rules are load-bearing.
3. Never let detection paths create official transactions or delete evidence.
4. `Format.kt` date contract before touching any date code (Bogotá UTC−5 bug history).
5. `ParserRegistry.parse(raw, sender)` — sender-aware; text-only is fallback.
6. Validate with `./gradlew :app:testDebugUnitTest` (JDK 21 auto-provisions).

## References

`ARCHITECTURE.md` · `DATA_MODEL.md` · `WORKFLOWS.md` · `DECISIONS.md` ·
`CURRENT_STATUS.md` · `TESTING.md` · `PERFORMANCE.md` · `.agents/master-prompt.md` ·
`supabase/migrations/20260925000000_finance_tracker_sync.sql`

---

# Agent Continuation Guide

## Before changing code

- Identify which pipeline stage the change touches (capture → parse → correlate → review → persist → sync). Changes must not collapse stages.
- Read the exact file first; prefer the symbols/paths named in `ARCHITECTURE.md`.
- Check `CURRENT_STATUS.md` for known issues in that area; check `DECISIONS.md` for why the current shape exists.

## Critical invariants

- Positive `Long` amounts; transfers excluded from totals (`Money.totalsOf`).
- `UNKNOWN` parse kinds → edit form via `AmbiguousKind`; unresolvable accounts →
  `NeedsAccountSelection`. Never invent a default account silently
  (`suppressAccountDefault` pattern in the add form).
- Fingerprint UNIQUE + `insertIgnore` = idempotency; do not weaken the sender gate
  (`SupportedSmsSenders` is fail-closed by design).
- Sync: official tables only; tombstones for deletes; claim-before-write for new
  remote IDs; LWW local-wins ties; never apply remote deletes locally.

## Dangerous areas

- `CopAmountParser`, `ParserUtils.extractTimestamp`, `Migrations.kt`,
  `SyncEngine.run`, RLS migration SQL, release signing config, `minSdk`.
- `ConfirmPendingItem` (confirm semantics) and `IngestSourceMessage.correlate`
  (join order: purchase first, then transfer on solo candidates only).

## Established patterns

- Pure `object` scorers (`PurchaseCorrelation`, `TransferMatcher`,
  `CandidateMerger`, `AccountResolver`, `SyncDecisions`) + thin use cases +
  hand fakes in tests.
- Verbatim production messages as parser test fixtures.
- ViewModels emit codes/flags; composables resolve strings.
- One UI fix pattern for large fonts: `FlowRow` wrap or `horizontalScroll`, single
  `LazyColumn`, `maxLines=1` on short labels.

## Patterns to avoid

- New string literals in UI/VMs (use resources); `catch (Exception)` around sync
  init (use `Throwable` — backend init throws `Error`s); adding network/parsing/
  matching logic to `service/` forwarders; destructive migrations; guessing at
  ambiguous amounts/dates.

## Required validation

- `./gradlew :app:assembleDebug` + `./gradlew :app:testDebugUnitTest` (expect ~150
  pass). Parser changes: add/extend verbatim-fixture tests. Schema changes: new
  migration + `MigrationChainTest` coverage, keep `app/schemas/` export. i18n
  changes: verify EN/ES name + format-arg parity. Release changes: `apksigner
  verify`, bump `versionCode`.
- Install on device (`installDebug`) for permission/notification/receiver behavior;
  unit tests cannot cover those.

## Highest-value next steps

See `CURRENT_STATUS.md` (planned/TODO). Recurring themes: more real-message
fixtures as they arrive, on-device verification of new sender codes, and keeping
ES copy quality high.
