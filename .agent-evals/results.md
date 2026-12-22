# OpenCode comparison • DeepSeek V4.1 Flash 1214 Free

OpenCode 2.5.1, one read-only session per [prompt](cases.json) at each revision. Session metadata matched `opencode/deepseek-v4.1-flash-free`. The catalog identified 1214 for both runs. [Review criteria](rubric.md) applied to both sets.

| Task | 54c228e | a4a4cb7 | Calls before → after |
| --- | --- | --- | --- |
| Handoff | Caveat | Pass | 22 → 19 |
| Nequi | Caveat | Pass | 26 → 24 |
| Voice | Pass | Pass | 20 → 13 |
| Room | Pass | Pass | 25 → 26 |
| UI | Pass | Pass | 13 → 9 |
| Release | Pass | Caveat | 12 → 16 |

All six found AGENTS.md in both rounds. The retest named SpokenTransaction.kt correctly and scoped the Nequi gap to incoming Bre-B pairing. The handoff identified the dirty plan and stale test claim. Editable review still needs a view-model or UI check. The release answer blurred equal and lower codes and described signing configuration loosely. Store the keystore separately and reference its path in local.properties.

Across these six tasks, calls fell from 118 to 107, tool errors from 6 to 3, and summed unique read paths per task from 75 to 72. Reported input tokens rose from 138,457 to 154,020 and output from 9,246 to 9,627, excluding separate cache counters. Both runs reported zero model cost.

Two extra checks outside the totals passed both times. The versioning follow-up correctly separated sideloads from Play rules. The voice control on 3dc31a7 took 14 calls each time. The retest used isolated snapshots with synthetic history. Results vary across sessions and cannot isolate the effect of the indexes.
