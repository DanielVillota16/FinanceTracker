# Database migration

1. Map the change in the [data model](../../docs/architecture/data-model.md). Identify local-only fields, old defaults and whether remote DTOs, ownership or rollback compatibility change.
2. For Room, increment [FinanceDatabase](../../app/src/main/java/doug/financetracker/data/local/database/FinanceDatabase.kt), add an explicit step to [Migrations.ALL](../../app/src/main/java/doug/financetracker/data/local/database/Migrations.kt) and build. Commit the new [export](../../app/schemas) alongside existing exports. Do not rewrite history or enable destructive fallback.
3. Extend [MigrationChainTest](../../app/src/test/java/doug/financetracker/db/MigrationChainTest.kt) with pre-upgrade data. Verify old records, keys, backfills, links and fresh creation. Run `./gradlew :app:testDebugUnitTest --tests '*MigrationChainTest' --tests '*DatabasePipelineTest'`.
4. If cloud data changes, add a new timestamped [SQL migration](../../supabase/migrations), test RLS and rollback on [disposable local data](../../docs/development/testing.md), then document rollout order and compatibility. Keep production changes separate.
5. Report schema versions, upgrade evidence, risks and recovery options. Stop release on data loss or a missing migration path.
