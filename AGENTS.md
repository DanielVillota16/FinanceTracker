# FinanceTracker

Single entry point for coding agents. Start here and follow only the links relevant to the task.
Check `git status -sb` and the current branch before editing. Preserve unrelated work.
The [project map](docs/INDEX.md) lists deeper references. Archived plans are historical.

Find [symbols](docs/generated/symbols.md), [JUnit cases](docs/generated/tests.md), [coverage and gaps](docs/development/coverage.md) and [Room tables](docs/generated/database.md) on demand. Refresh with `python3 scripts/index.py --write` after declaration or schema changes.

## Choose a route

| Change | Read first |
| --- | --- |
| Home, filters, manual entry | [Transactions](docs/features/transactions.md) |
| Charts, icons, theme, localization | [Appearance](docs/features/appearance.md) |
| Voice, Spanish amounts | [Voice](docs/features/voice-input.md) |
| SMS, notifications, bank formats | [Detection](docs/features/bank-detection.md) |
| Matching, duplicates, confirmation | [Review](docs/features/pending-review.md) |
| Accounts, ownership | [Accounts](docs/features/accounts.md) |
| Room, schema, migrations | [Data model](docs/architecture/data-model.md) |
| Supabase, reset, daily job | [Backup](docs/features/sync-and-backup.md) |
| Wiring, navigation, DI | [Architecture](docs/architecture/overview.md) |

## Rules for every change

- Room is authoritative. Keep COP positive whole `Long` pesos. Transfers require two distinct accounts and never enter income or expense totals.
- Require explicit approval in the UI for every detected or dictated transaction. Retain evidence through review. Keep raw alerts, transcripts and pending records local to the app.
- Preserve stable IDs, fingerprints, migration history, ownership checks and retry safety. Never use destructive migration fallback.
- Use synthetic fixtures. Keep keys, local settings, real financial records, audio and device identifiers out of Git and reports.
- Use disposable emulators and local services. Only access production, distribute builds, change a physical phone or publish Git refs when the user authorizes that action.
- Use existing repositories and manual DI. Keep UI text in English and Spanish resources. Keep the UTC-midnight form date contract.
- Update affected guides in the same change. Confirm behavior in code and tests when a document disagrees.

## Workflow

[Feature](.agents/workflows/feature.md) · [Bug fix](.agents/workflows/bugfix.md) · [Migration](.agents/workflows/database-migration.md) · [Review](.agents/workflows/code-review.md) · [Release](.agents/workflows/release.md)
To resume work, follow the [handoff](docs/work/README.md). Run `git status -sb`, `git log -3 --oneline`, `git diff --cached` and `git diff` as separate commands from the repo root. For concurrent writers use [separate worktrees](CONTRIBUTING.md).

## Procedures

Open the relevant Markdown directly even if the client has no skill support.
[Bank parser](.agents/skills/finance-parser/SKILL.md) · [Test selection](.agents/skills/finance-testing/SKILL.md) · [Release](.agents/skills/finance-release/SKILL.md)
Use [Android design](.agents/skills/mobile-android-design/SKILL.md), [Supabase](.agents/skills/supabase/SKILL.md) or [Postgres](.agents/skills/supabase-postgres-best-practices/SKILL.md) as optional references.

## Verify

Use `scripts/find-symbol.sh NAME` or `scripts/find-tests.sh QUERY` to locate declarations. If shell access is limited, search the linked indexes. Confirm the path in source before citing it.

[Set up](docs/development/setup.md) then run focused [tests](docs/development/testing.md).
Run [scripts/verify.sh](scripts/verify.sh) for app changes, or `scripts/verify.sh --quick` for docs only.
Use the [isolated emulator](docs/development/emulator.md) for Android behavior.

- Verify each cited path and declaration in the checkout. Kotlin symbols may live in differently named files.
- Read the assertion and fixture before claiming coverage. Specify the scenario, channel and direction. Search related suites before reporting a gap, and scope negative claims to what you checked.
- For consequential claims, cite the file, test or command that verifies them. Label inferences and unverified details, including what would settle them.
- Separate code inspection, commands actually run, and proposed checks. Report skipped checks and risks. Avoid running the same suite twice.
- Verify platform claims with official documentation when permitted. Distinguish project policy from Android behavior and store requirements. If evidence is unavailable, flag the uncertainty.
