# TESTING.md

## How to run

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

After parser/sync/permission changes: install via `installDebug`, paste synthetic messages in test-ingest, run historical import, confirm/dismiss a candidate, toggle airplane mode during sync, revoke/regrant SMS access, switch EN↔ES.

## Recommended tests for future changes

- New message shape → synthetic fixture preserving the message format + registry routing test if sender is new.
- New matcher gate → positive pair + order-symmetry + at least 3 negatives.
- Schema change → new migration + extend `MigrationChainTest`; keep `app/schemas/` export.
- New UI string → add to both locales; check format-arg parity (script in commit history greps `%` args).
- New ViewModel message → code/enum + screen resolution, never literals.

## Isolated Android checks

Use an empty, disposable AOSP emulator with adb, SMS and sqlite3 available.
Run `ANDROID_SERIAL=emulator-5580 scripts/test-emulator.sh` with its actual serial.
The script clears only the .uitest package and leaves a synthetic SMS in the
emulator inbox. Reimport is limited to the current run. The debug-only
`-PfinanceDeviceTest=true` option sets a separate package and disables Supabase.
The suite checks navigation, duplicate ingestion, explicit confirmation, SMS
broadcast delivery and inbox reimport after confirmation. Repeat at large
font sizes and in Spanish. Do not distribute the .uitest APK.

## Local backup integration

Use a disposable Supabase CLI project with the repository migrations, email
confirmation disabled and no real user data. Set `FINANCE_LOCAL_ANON_KEY` to its
local anonymous key and `FINANCE_LOCAL_PORT` to the API port (default 54321).
Run `./gradlew :app:testDebugUnitTest --tests '*LocalBackupTest' --rerun-tasks`.
This test always uses 127.0.0.1, creates a synthetic user, uploads a tagged
purchase, simulates conflicting edits across two databases, and restores to
a third empty database. Without the key it skips. Use `supabase/tests/sync.sql`
with an authenticated disposable identity to verify rollback on invalid links.

## Voice entry

Run SpanishVoiceParserTest for amount, date, category and account suggestions.
On a disposable AOSP emulator with no speech provider, scripts/test-emulator.sh
exercises long press, typed fallback, duplicate checks and explicit confirmation.
FixtureSpeechService lives in the instrumentation APK and delivers synthetic
partial and final results through Android's recognition service. These tests
do not measure transcription accuracy. To check actual dictation, grant microphone
access on a device with a Spanish model, dictate a short expense, check the
editable review and cancel. Verify that a short tap still opens manual entry.
