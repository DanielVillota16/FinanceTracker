# FinanceTracker

Private Android app (single user, sideloaded) for precise manual recording of
income/expenses, with automatic detection from bank SMS and app notifications.
UI in English and Spanish, amounts in COP (exact `Long` pesos — never floating point).

## Architecture (offline-first)

```text
SMS / Notification
        ↓
   SourceEvent            accepted evidence, retained locally until reset
        ↓
     Parser               deterministic regex rules, no network/AI
        ↓
ParsedTransaction ─→ PurchaseCorrelation / TransferMatcher (evidence-scored)
        ↓
TransactionCandidate     one logical movement, 1..n source events
        ↓
  Pending Review ─→ user confirms/edits/dismisses
        ↓
Official Transaction ─→ Room (source of truth) ─→ Supabase backup (opt-in)
```

Transfers (`Bancolombia → Nequi`) are structurally distinct and never counted
as income/expenses. Automatic detections never become official records without
explicit confirmation; weak evidence stays separate for the user to resolve.

## Setup

1. Open in Android Studio (or `./gradlew :app:assembleDebug`).
2. **Sync is optional.** Without keys the app is fully offline. To enable
   remote backup, add to gitignored `local.properties`:
   ```properties
   SUPABASE_URL=https://<project>.supabase.co
   SUPABASE_KEY=<publishable key — never the service-role key>
   ```
3. Apply the SQL files in `supabase/migrations/` in timestamp order.
   For an existing installation of the original schema, apply only
   `20261216000000_atomic_backup.sql` before upgrading the app. It requires
   the original owner policies and adds the conditional save RPC. Missing
   RPCs cause uploads to fail and remain pending until the migration runs. Enable Email auth (disable
   "Confirm email" or confirm the address).
4. In the app: grant SMS access and notification access from Settings, run a
   historical import, then sign in and Sync now.

Only transactions, accounts, tags and their links sync. Raw SMS/notification
text, source events and candidates never leave the device.

### Spanish voice entry

Hold **+**, allow microphone access and say “Me gasté quince mil en una arepa”.
Review the suggested fields and choose an account before saving. A short tap
still opens the manual form. If offline Spanish is unavailable, type the phrase,
download an offered model or opt into system dictation for one attempt.
The system provider may process audio online.

### Menta appearance

Settings → Home chart selects Off, Ring or Bars. The ring counts each expense
once under its alphabetically first category, grouping smaller slices when
there are more than five. Bars show local days or grouped intervals for
longer periods. Tap a bar for its dates and amount. Both follow Home filters
and exclude transfers.

Categories reuse the existing tags. Choose an icon when creating a category
or tap a category in Settings to edit its icon. Quick add uses suggested icons.
Icon overrides and chart choice are device preferences outside Supabase sync.
The amount editor displays comma grouping while storing integer pesos.

DM Sans is bundled under the SIL Open Font License in
`app/src/main/assets/DM-Sans-OFL.txt`. Icons come from the Apache-2.0
[Material Design Icons](https://github.com/google/material-design-icons)
via Compose Material Icons Extended.

### Daily backup

After signing in, turn on **Daily backup when connected** in Settings to
schedule the same two-way sync as **Sync now**. Android chooses the run
time based on network availability and power management. The schedule
survives a reboot. Signing out or resetting cancels it. This updates the
current cloud copy and does not keep historical snapshots.

The sync engine uploads up to four independent transactions at once.
Accounts and tags go first. Each transaction and its tag links still use
one conditional save with a stable ID. No additional SQL migration is needed
after the atomic backup migration.

## Testing a detection without spending money

Settings → Test ingestion: paste a bank SMS or a `title + newline + text`
notification body. Re-ingesting is idempotent (reports Duplicate).

## Tests

`./gradlew :app:testDebugUnitTest` — pure JVM tests (parsers, COP amounts,
correlation/matching, fingerprinting, sync decisions, DTOs) plus Robolectric
suites over a real database (migration chain 1→5, idempotent ingestion,
2-events→1-candidate→1-transaction). Room schemas are exported to
`app/schemas/` and migrations are explicit — no destructive fallback.

## Layout

```text
domain/model|parser|correlation|usecase|repository   pure business logic
data/local(entity|dao|database)                      Room (source of truth)
data/remote/supabase                                 client, auth, sync engine
data/repository                                      Room-backed implementations
service/sms|notification                             thin system forwarders
ui/screens|components|navigation                     Compose + Material 3
```

## Release signing recovery

Keep the original release keystore in an encrypted backup separate from this Mac.
Store its alias and passwords in a password manager. Never commit the keystore
or local.properties. Before distributing a new build, restore the backup to a
temporary private directory and compare its SHA-256 certificate fingerprint
(`keytool -list -v -keystore <restored-file>`) with the previous APK
(`apksigner verify --print-certs <previous.apk>`). Increment versionCode and
test an in-place update on a disposable device. Uninstalling the old app can
erase unsynced records and local evidence.
