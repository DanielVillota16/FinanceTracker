# AGENTS.md — FinanceTracker operating manual

Private single-user Android app (`doug.financetracker`): manual COP income/expense
recording + automatic detection from bank SMS and app notifications. Offline-first;
Room is the source of truth, Supabase is opt-in backup only.

## Stack

Kotlin 2.2.10, Compose + Material 3, Room 2.8.4 (KSP), Navigation Compose,
Coroutines, DataStore Preferences, supabase-kt BOM 3.2.6 (Auth + PostgREST,
OkHttp engine), kotlinx.serialization. minSdk 26, target/compile 37. JUnit4 +
`kotlinx-coroutines-test` + Robolectric 4.17 (SDK 35 sandbox).

## Layout

```text
domain/model|parser|correlation|usecase|repository  pure logic (no Android)
data/local(entity|dao|database|mapper|relation|preferences)  Room, source of truth
data/remote/supabase  provider, auth, sync engine, reset  (official data only)
data/repository       Room-backed repo implementations
service/sms|notification  thin system forwarders (no business logic)
ui/screens|components|navigation  Compose UI; VMs hold codes, screens resolve strings
util/  Format.kt (dates, COP parsing)
```

## Invariants (do not break)

- Amounts are `Long` COP pesos, always positive; direction comes from type. Never Float/Double.
- TRANSFER is structurally distinct (`sourceAccountId` + `destinationAccountId`) and excluded from income/expense totals.
- SMS/notification → `SourceEvent` → parser → `ParsedTransaction` → correlation → `TransactionCandidate` → Pending Review → user confirms → official `Transaction`. Nothing auto-creates official records.
- `SourceEvent`s are never deleted. Correlation never deletes/merges rows; it only links reviews to candidates.
- Parsers are deterministic regex, offline, never throw on malformed input (LOW + warnings). `UNKNOWN` kinds route to the edit form, never auto-confirm.
- Sync moves official data only (accounts, tags, transactions, links). Raw SMS/notification text, source events, candidates never leave the device. Publishable key only; service-role key must never enter the codebase.
- Conflict rule: last-write-wins on `updatedAt`, local-wins ties. Remote deletes are never applied locally; local deletes replay via tombstones.
- ViewModels never hold user-visible strings: enums/codes + screen-side `stringResource`. Exception/backend messages stay raw (dev-facing).

## Conventions

- Manual DI: `AppContainer` in `FinanceTrackerApp.kt` (no Hilt). UI accesses data only via repositories/use cases.
- DB: `FinanceDatabase` v5, 8 entities, `exportSchema=true`, schemas in `app/schemas/`. Explicit `Migrations` 1→5; no destructive fallback. New schema change = new migration + test.
- i18n: `values/strings.xml` (EN) + `values-es/strings.xml` full parity incl. plurals; reset phrase is locale-dependent. Dates follow app locale; money stays `es-CO`. In-app switch needs API 33+, guarded.
- Dates: `Format.kt` contract — form date = UTC midnight of local day (`startOfLocalDayUtc` for prefill/default, `startOfUtcDay` for picker output, `formatFormDate` reads UTC).
- Tests: fakes + `runTest`/`StandardTestDispatcher`/`setMain`; DB tests are Robolectric (`@Config(sdk=[35])`, JDK 21 toolchain pin). Use synthetic, format-preserving SMS fixtures in parser tests.

## Commands

```bash
./gradlew :app:assembleDebug            # build
./gradlew :app:testDebugUnitTest        # full unit suite
./gradlew :app:assembleRelease          # signed release (needs gitignored local.properties keys)
```

## Do not casually change

`CopAmountParser` rules, correlation/matcher gates (`PurchaseCorrelation` 15-min, `TransferMatcher` 60-min), fingerprinting, RLS migration, `minSdk`, supabase-kt pin (3.8.x needs Kotlin 2.4), release keystore (gitignored, backs up nowhere automatically).

## Priorities

Stability of capture/classification over new features. Non-goals: budgeting, goals, investments, bank APIs, multi-user, cloud AI classification, dashboards.

## Deeper docs

Start at `docs/PROJECT_CONTEXT.md` (includes Agent Continuation Guide), then `ARCHITECTURE.md`, `DATA_MODEL.md`, `WORKFLOWS.md`, `DECISIONS.md`, `CURRENT_STATUS.md`, `TESTING.md`, `PERFORMANCE.md`. Historical plans in `docs/archive/` are reference only.
