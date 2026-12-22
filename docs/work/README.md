# Resume work across clients

Use one folder per substantial task. For a new task, choose a short unique slug and run from the repository root:

```sh
task=voice-review
mkdir -p docs/work/active
mkdir "docs/work/active/$task" && cp docs/work/templates/*.md "docs/work/active/$task/"
```

The four files progress from [outcome](templates/01-spec.md) through [plan](templates/02-plan.md), [current state](templates/03-progress.md) and [evidence](templates/04-verification.md). Keep progress short. Record decisions and observable results, never chat dumps, credentials or private input. Commit the folder with the relevant changes for another checkout.

## Resume a task

Read [AGENTS.md](../../AGENTS.md) and the requested [active task](active/README.md). Treat progress notes as claims to check. Run these read-only commands separately from the checkout root so a client can approve each one independently.

```sh
git status -sb
git log -3 --oneline
git diff --cached
git diff
```

Compare the recorded branch and base with the history. Identify staged, unstaged and untracked files separately. Check named changes in source and tests before proposing more work. If the base is older, inspect the intervening commits when authorized. If Git is unavailable, state exactly which facts remain unknown. A supplied status and diff can help, but label them as supplied evidence.

Resolve stale claims against the user request and current files. Name the smallest next check and run it when authorized. For read-only reviews, leave the task and working tree untouched.

When finished, move durable decisions to [architecture](../architecture/decisions/README.md), update affected feature guides and record verification in the PR. Retire the task folder in the finishing commit once its contents are preserved in Git.
