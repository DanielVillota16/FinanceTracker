# Testing

See [coverage and gaps](coverage.md) for specific assertions and manual checks.

## Repository checks

Run from the root. The [verification script](../../scripts/verify.sh) exits on failure.

| Command | Scope |
| --- | --- |
| `scripts/verify.sh --quick` | Bash syntax, [six onboarding routes](onboarding.md), guide links, English/Spanish keys and format arguments, common private paths and credential patterns |
| `scripts/verify.sh` | Quick checks plus debug build, unit and Room tests, lint and unexpected Room schema changes |
| `ANDROID_SERIAL=emulator-5580 scripts/verify.sh --emulator` | All checks plus the [isolated suite](emulator.md) on the specified disposable emulator |

The credential check covers tracked and new non-ignored files in the checkout. It cannot certify a clean Git history. Review staged changes separately. Review and stage intentional schema changes before the final run. Gradle reports are under `app/build/reports/`. An unconfigured LocalBackupTest skips. Report this separately.

[GitHub Actions](../../.github/workflows/ci.yml) uses a clean checkout, read-only repository permissions and a disposable API 34 AOSP emulator. No release secrets or production services are required.

## Source lookups

```sh
scripts/find-symbol.sh SpanishVoiceParser
scripts/find-tests.sh Nequi
scripts/check-coverage-map.sh
scripts/validate-docs.sh
```

These offline lookups use the repository’s declaration conventions. They index unindented types and functions under `app/src/*/java` and JUnit methods by filename and method name. Search the source for nested or unusual declarations. `scripts/validate-docs.sh` also checks generated indexes for drift.

## Focused commands

```bash
./gradlew :app:testDebugUnitTest        # full suite
./gradlew :app:testDebugUnitTest --tests "doug.financetracker.parser.*"
./gradlew :app:assembleDebug           # build check
./gradlew :app:assembleRelease         # signed release (needs local.properties keys)
```

Unit-test execution pins to JDK 21 toolchain (auto-provisioned); Robolectric DB
tests pin sandbox to SDK 35 (`@Config(sdk=[35])`) — the 36 sandbox hits untamed
framework internals. Both pins are load-bearing; do not remove without replacing.

## Framework

JUnit4 + `kotlinx-coroutines-test` (`runTest`, `StandardTestDispatcher`, `setMain`/`resetMain`) + hand-written fakes implementing repository interfaces (no Hilt, no MockK/Mockito) + Robolectric only for `db/` tests. Style: `launch { vm.candidates.collect {} }` + `advanceUntilIdle()` to drive `WhileSubscribed` flows in VM tests; always `cancel()` collector jobs (else `UncompletedCoroutinesError` hangs ~1 min per test).

## Coverage (JVM and Robolectric)

- `parser/`: `Bancolombia` (incl. verbatim SMS: service-tail purchase, Davivienda transfer, QR-to-llave, short-year + long suffix), `Bbva` (verbatim Play Store + physical fixtures), `GoogleWallet` (title-as-merchant, mask-glyph variants, null timestamp), `Nequi`, `Davibank`, `CopAmountParser` (all separator shapes + malformed→null), `ParserRegistry` (sender routing, first-named-bank fallback), `NotificationParserRegistry` (SMS/notification isolation).
- `correlation/`: `PurchaseCorrelation` (real BBVA+Wallet and Bancolombia+Wallet pairs, order symmetry, 9 negatives, merchant similarity), `TransferMatcher` (real-parser pair, order symmetry, 9 negatives incl. confident-expense-never-matches), `CandidateMerger`, `AccountResolver` (suffix/institution/ambiguity/ownership).
- `ingest/`: `ConfirmPendingItem` (7 scenarios via fakes + transfer-candidate confirm), `SourceFingerprinter`, `PendingMappers` round-trips.
- `db/` (Robolectric, real DB): `MigrationChainTest` (v1→5 with data + backfills), `DatabasePipelineTest` (idempotent ingest, BBVA+Wallet expense, transfer pair), `ResetWipeTest`.
- `service/`: `SmsIngestion` (allowlist, exact-numeric, extras, import tally), `SmsSenderSettings` (DataStore round-trip), `MonitoredPackages`.
- `sync/`: `SyncDecisions`, `RemoteModels` (snake_case + integer JSON), `ResetPhrase`.
- `add/`, `pending/`, `transactions/`, `util/`: prefill resolution, bulk counts, filter set/clear, Bogotá-zone date contract (pins `TimeZone` + `Locale`).

## Remaining physical device checks

Verify carrier SMS, notification access, real permission dialogs, OEM battery restrictions and Samsung Easy Mode on hardware. Emulator SMS and large-font tests only approximate these conditions.

## Manual verification checklist

On a disposable emulator with the isolated test build, paste synthetic messages in test-ingest, run historical import, confirm/dismiss a candidate, use a separate disposable local integration environment for sync, revoke/regrant SMS access, switch EN↔ES.

## Recommended tests for future changes

- New message shape → synthetic fixture preserving the message format + registry routing test if sender is new.
- New matcher gate → positive pair + order-symmetry + at least 3 negatives.
- Schema change → new migration + extend `MigrationChainTest`; keep `app/schemas/` export.
- New UI string → add to both locales; check format-arg parity.
- New ViewModel message → code/enum + screen resolution, never literals.

[Disposable emulator and speech tests](emulator.md)

## Local backup integration

Use a disposable Supabase CLI project with the repository migrations, email
confirmation disabled and no real user data. Set `FINANCE_LOCAL_ANON_KEY` to its
local anonymous key and `FINANCE_LOCAL_PORT` to the API port (default 54321).
Run `./gradlew :app:testDebugUnitTest --tests '*LocalBackupTest' --rerun-tasks`.
This test always uses 127.0.0.1, creates a synthetic user, uploads a tagged
purchase, simulates conflicting edits across two databases, and restores to
a third empty database. Without the key it skips. Use `supabase/tests/sync.sql`
with an authenticated disposable identity to verify rollback on invalid links.
