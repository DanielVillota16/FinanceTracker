# PERFORMANCE.md

No measured production performance problems are evidenced in the repo (no
benchmarks, traces, or profiling artifacts found). Everything below is graded
accordingly. Single-user scale makes most of these non-urgent by design.

## Measured problems

None. No profiling data exists; do not claim otherwise.

## Potential bottlenecks (theoretical, ordered by expected value)

### 1. Correlation scan is O(queue) per ingest — LOW priority
- Current: `IngestSourceMessage.correlate` loads `findRecentPending(100)` and scores each with pure functions, inside the ingest transaction.
- Why maybe a problem: 100-row scan per SMS is trivial today, but the queue could grow into hundreds of unreviewed items on a neglected device.
- Evidence: code inspection only (`CORRELATION_LOOKBACK=100`).
- Benefit if fixed: bounded ingest latency. Complexity: low (index already exists on status; could prefilter by amount via query). Profile first: only if queue > ~500 observed.
- Recommendation: leave until measured.

### 2. `observeDetails` combines two full-table flows — LOW priority
- Current: `RoomTransactionRepository.observeDetails` combines `observeAllWithTags()` with `observeAll()` accounts and maps everything per emission.
- Why maybe a problem: every account edit re-emits and re-maps all transactions.
- Evidence: code inspection. At single-user scale (hundreds of rows) this is negligible.
- Recommendation: leave; revisit only with visible list jank (profile with Macrobenchmark first).

### 3. Sync pulls full tables every run — LOW priority
- Current: `SyncEngine` selects all remote accounts/tags/transactions/links each run; no delta watermark.
- Why maybe a problem: bandwidth + latency grow linearly with history; links table rewritten wholesale per pushed tx.
- Evidence: code inspection. Correct at current scale; RLS keeps result sets to one user.
- Recommendation: add `updated_at_ms > lastSync` watermark only if syncs become noticeably slow. Complexity: medium (needs durable watermark + tombstone interplay). Profile first.

### 4. Seed inserts off-thread without completion signal — LOW risk, correctness-adjacent
- Current: `SeedCallback.onCreate` fires raw inserts on a single-thread executor; first UI read could race the seed.
- Evidence: code comment acknowledges main-thread constraint. Unobserved in practice (Room opens before UI reads).
- Recommendation: convert to `createFromAsset`/suspending callback or gate first read; complexity low. Priority low.

### 5. Startup does best-effort sync on the main composition — LOW priority
- Current: `FinanceTrackerRoot` launches `syncNow()` in `LaunchedEffect(Unit)`.
- Cost: one coroutine + early network; swallowed failures. Fine, but it competes with first-frame DB load.
- Recommendation: defer to `RepeatOnLifecycle(STARTED)` + small delay, or `WorkManager` periodic sync (also enables background backup). Complexity medium. Only if startup feels slow.

### 6. Build/dev performance — INFORMATIONAL
- KSP + Robolectric + JDK 21 provisioning make clean builds slow (~1 min+ assemble). Incremental builds are fine. `android.disallowKotlinSourceSets=false` and config-cache reuse are already in place. No action.

### 7. Battery — INFORMATIONAL
- Receivers are manifest-declared, event-driven, no polling; listener skips ongoing notifications; services do no network. Nothing to optimize.

## What NOT to do

- Do not add indexes "just in case": existing indices (fingerprint unique, status, candidateId, date, owner) already cover the hot paths.
- Do not cache parsed results across processes: parsers are microseconds-cheap and inputs change.
- Do not introduce pagination/virtualization before measured jank.
