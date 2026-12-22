# CURRENT_STATUS.md

## Upgrade notes

Apply `supabase/migrations/20261216000000_atomic_backup.sql` before enabling
backup on the new build. Android system backup and device transfer are
disabled for app data. An uninstall can permanently remove unsynced records
and local evidence. A Supabase restore only recovers official data.

Confirmations and edits from review now commit atomically. SMS inbox import
uses DATE_SENT when available and checks legacy DATE fingerprints. A provider
with no sent timestamp may still return a different receipt time. No fuzzy
time window is used. Historical duplicates are left untouched.

Capture failures produce generic FinanceCapture warnings in logcat without
message content. An SMS can be retried from the inbox. Notifications may be
lost if the OS stops delivery.


## Release baseline • v1.6.2 (11)

- Home includes search, custom dates, account and category filters, optional spending charts and a floating Add button. Settings supports account edits and category icons.
- Tap Add for manual entry. Hold for Spanish voice entry with editable review, typed fallback and a same-day duplicate warning.
- SMS covers Bancolombia, Nequi and Davibank. Google Wallet, BBVA and Nequi have notification parsers. Rejected login alerts stay out of review. The pending badge counts candidates.
- Room v5 stores local data. Backup is opt-in, with manual, startup and scheduled paths. Daily jobs use Android JobScheduler. Cloud sync has no point-in-time restore.

## Coverage limits

New BBVA transfer and ATM formats need fixtures. Unverified SMS senders can be added locally. Check OEM delivery, microphone quality, launcher badges and power management on hardware. Simulated speech tests exercise callbacks only.
