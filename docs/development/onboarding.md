# Evaluate an agent

Start a new session with no chat history. Ask which instructions it received automatically and check its claims against source and test assertions. [Offline route checks](../../scripts/walk_routes.py) test navigation only.

From a clean, trusted checkout run `python3 .agent-evals/run.py --dry-run` to exercise snapshot setup offline. For a live evaluation with OpenCode v2, choose a new output directory outside Git.

```sh
python3 .agent-evals/run.py --out ../finance-results
```

The live command sends prompts and selected tracked content to the model provider. It uses an isolated read-only profile and archived sessions. Use `--case voice` for one task, `--ref v1.6.2` for a release comparison, or `--model provider/id` to switch models. Confirm the live catalog entry before comparing runs because aliases can change.

Each session gets a fresh snapshot and synthetic Git history. Review local JSON answers against `.agent-evals/rubric.md`. Keep raw results private. Record only aggregate results and material findings in the repository.
