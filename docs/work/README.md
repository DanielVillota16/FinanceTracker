# Resume work across clients

Use one folder per substantial task. For a new task, choose a short unique slug and run from the repository root:

```sh
task=voice-review
mkdir -p docs/work/active
mkdir "docs/work/active/$task" && cp docs/work/templates/*.md "docs/work/active/$task/"
```

The four files progress from [outcome](templates/01-spec.md) through [plan](templates/02-plan.md), [current state](templates/03-progress.md) and [evidence](templates/04-verification.md). Keep progress short. Record decisions and observable results, never chat dumps, credentials or private input. Commit the folder with the relevant changes for another checkout.

To resume, read [AGENTS.md](../../AGENTS.md), find the requested task under [active](active/README.md), read progress and check branch, status and diff against its recorded base. Verify the latest claim with a focused check before continuing. Reconcile any disagreement using Git, tests and the user request.

When finished, move durable decisions to [architecture](../architecture/decisions/README.md), update affected feature guides and record verification in the PR. Retire the task folder in the finishing commit once its contents are preserved in Git.
