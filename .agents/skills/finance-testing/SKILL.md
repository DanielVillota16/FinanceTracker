---
name: finance-testing
description: Select and run isolated FinanceTracker Gradle, Room, Android or local backup checks for a change.
---

# Choose the smallest reproduction first

Read [testing](../../../docs/development/testing.md). Reproduce the bug on the parent behavior. Confirm the new assertion would catch the failure.

| Scope | Initial checks |
| --- | --- |
| Spoken amount | SpanishVoiceParserTest, PesoGroupingTest, then voiceArepa |
| Ingestion or matching | Parser, correlation and DatabasePipelineTest |
| Schema | MigrationChainTest, DatabasePipelineTest and ResetWipeTest |
| Sync | SyncDecisionsTest and RemoteModelsTest, plus LocalBackupTest against disposable localhost |
| Compose | Related view model, resources, then [emulator](../../../docs/development/emulator.md) |

```sh
./gradlew :app:testDebugUnitTest --tests '*SpanishVoiceParserTest'
```

Replace the pattern for the area changed. Run full verification from [AGENTS.md](../../../AGENTS.md) before handoff. Report test counts, skips and prerequisites. Differentiate synthetic callbacks from actual dictation, emulator SMS from carrier delivery, and unit tests from remote integration.
