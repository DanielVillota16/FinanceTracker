# CURRENT_STATUS.md

## Completed (verified in code; ~144 tests pass)

- Manual transactions: create/edit/delete, expense/income/transfer, tags, search + type/date/tag filters, account selection, active-filter summary + Clear.
- Detection: Bancolombia/Nequi/Davivienda SMS, Wallet/BBVA notifications, `SmsReceiver` + `SmsHistoryImporter`, sender allowlist + user extras, idempotent ingestion (fingerprint UNIQUE + `insertIgnore`).
- Review: candidates with primary/confidence/counterparties, confirm/edit/dismiss + bulk, prefilled edit form, evidence retained and expandable.
- Classification: expense/income/transfer, `AccountResolver` (suffix→institution→label, owned-only), Cash-as-account, ambiguous→review.
- Integrity: `PurchaseCorrelation`, `TransferMatcher`, exact pesos, `Format.kt` UTC-midnight contract, verbatim-fixture parser tests, DB constraints.
- Offline-first: Room v5 source of truth, retry-safe sync, failures never block.
- Sync: RLS migration, publishable-key-only, deterministic LWW local-wins, tombstones, session/config guards, reset with type-to-confirm.
- Hardening: explicit migrations 1→5 + schemas, real-DB tests, permission resume-refresh, ongoing-notification guard, security/a11y audit, README.
- i18n: EN + ES full parity, per-app switch (API 33+), locale-aware dates, es-CO money.
- Release: minSdk 26, signed release config, custom launcher icon, Easy-Mode layout fixes.

## Partially implemented / known gaps

- BBVA parsers cover credit-card purchases only; BBVA transfers/ATM shapes are minimal by design (owner has no such products). New real messages → add fixtures.
- Davibank/Nequi sender IDs beyond verified codes rely on user-added extras until confirmed on-device.
- Parser warnings on pending cards are English analyst text (persisted snapshots) — translating them needs a domain-model change, not yet done.
- No reporting/dashboard (explicit non-goal); data model supports it (`Money.totalsOf` pattern).
- No selective/point-in-time restore: sync merges LWW; restore = full pull into empty DB.

## Planned (from master plan, not started)

- Nothing from Phases 1–8 remains unimplemented. Open threads are reactive: new message fixtures, new sender codes, ES copy polish, on-device verification of new flows.

## TODOs in code

- None: `TODO|FIXME|HACK|XXX` grep over `app/src/main/java` returns only one doc-comment line mentioning the word "shape" contextually (no action items).

## Known bugs / tech debt

- None open that are evidenced in code. Recently fixed (history): yesterday-date bug, sync duplicates, deaf SMS receiver (missing `RECEIVE_SMS` request), cross-bank misrouting, Ktor-engine launch crash, Easy-Mode overflows.
- Watch items: `SeedCallback` inserts off-thread via raw SQL (race if DB read immediately on first launch — INFERRED, unobserved); `findRecentPending(LOOKBACK=100)` bounds correlation scanning (fine at single-user scale); `ResetManager.wipeRemote` uses unfiltered table deletes (relies on RLS scoping — correct but worth knowing).

## Unresolved questions

- NEEDS CONFIRMATION: whether `pending_bulk_*` plural `one` forms are exercised anywhere (single-select bulk of 1 is possible but untested in UI).
- UNKNOWN: real-world shapes for BBVA transfers/ATM (no owner products, no fixtures).
- UNKNOWN: whether the other household member's device/Android version for the shared APK needs minSdk < 26 (currently 26; supabase-kt floor).
