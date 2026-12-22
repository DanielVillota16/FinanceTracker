# Feature

1. Describe the user outcome, edge cases and exclusions. Identify the route in [AGENTS.md](../../AGENTS.md). Start a [handoff](../../docs/work/README.md) when work spans sessions.
2. Trace the relevant entry point through storage and UI. For schema changes use the [migration checks](database-migration.md). Establish the expected behavior with a focused test.
3. Deliver a small working change. Update feature notes and both locales where needed. Preserve existing offline paths.
4. Run [verification](../skills/finance-testing/SKILL.md) and review the diff against each acceptance criterion. Record any untested device behavior before handing off.
