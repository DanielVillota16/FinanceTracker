# Contributing to FinanceTracker

Start at [AGENTS.md](AGENTS.md) for project rules and routes. See [setup](docs/development/setup.md) and the [test guide](docs/development/testing.md). Use the Gradle wrapper and existing Kotlin conventions. Keep new abstractions proportional to the task.

## Changes and handoffs

- Start a topic branch from the intended base. Keep commits small and buildable. Include tests and related documentation with the change.
- For a small fix use the commit and PR description. For work that spans sessions use the [handoff template](docs/work/README.md). Keep sensitive examples synthetic.
- Review `git status -sb`, `git diff --cached` and `git diff --cached --check` before committing. Stage explicit paths. Document verification, including skips.

## Parallel development

Use one writer per branch. Give another agent its own checkout, for example from a clean repository root:

```sh
git worktree add -b feature/voice-review ../FinanceTracker-voice main
git worktree list
```

Open the new root in the second client. Use ANDROID_HOME for SDK location. Ignored local.properties and signing keys stay in the original checkout. Assign separate disposable emulator serials and local service ports. Agree on ownership of shared files such as string resources, schema versions and migration timestamps.

Bring integrated changes into the next branch and rerun verification. Remove a worktree only after checking its status and preserving all work. Avoid forced removal, history rewrites and simultaneous writes to the same checkout.
