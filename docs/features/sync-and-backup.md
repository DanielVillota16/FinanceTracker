# Backup and reset

[SyncEngine](../../app/src/main/java/doug/financetracker/data/remote/supabase/SyncEngine.kt) handles startup, Settings and the optional [daily job](../../app/src/main/java/doug/financetracker/service/DailyBackup.kt). Check session and owner before writes. Replay local tombstones, then push accounts, tags and transactions with links. Pull pages using stable IDs. [SyncDecisions](../../app/src/main/java/doug/financetracker/data/remote/supabase/SyncDecisions.kt) accepts a newer remote timestamp and keeps local ties. Remote absence never deletes a local record.

Only accounts, tags, transactions and links sync. Preserve RLS and the [conditional atomic save](../../supabase/migrations/20261216000000_atomic_backup.sql). The job requires network and is scheduled by Android. This is a current copy, with no historic snapshots. Reset can permanently remove local evidence. Never exercise it on user data.

Run SyncDecisionsTest, RemoteModelsTest, ResetWipeTest, the [local integration check](../development/testing.md) and emulator case `dailySchedule` as applicable.
