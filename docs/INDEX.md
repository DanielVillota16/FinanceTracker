# Project map

For a specific feature, start in the [routing table](../AGENTS.md). These references cover cross-cutting tasks.

| Question | Reference |
| --- | --- |
| Where are Kotlin components wired? | [Architecture](architecture/overview.md) |
| How does evidence turn into a transaction? | [Data flow](architecture/data-flow.md) |
| Which constraints survive sync? | [Data model](architecture/data-model.md) |
| Why did we choose this design? | [Decisions](architecture/decisions/README.md) |
| What should we measure? | [Performance hypotheses](architecture/performance.md) |
| How do I build and check changes? | [Setup](development/setup.md) · [Testing](development/testing.md) · [Emulator](development/emulator.md) |
| What shipped and how do I upgrade? | [Release notes](development/release-notes.md) · [Signing](development/releasing.md) |

[Task handoffs](work/README.md) · [Contributing and parallel branches](../CONTRIBUTING.md)

## Opening the project in another client

Use [the six onboarding exercises](development/onboarding.md) to evaluate a fresh session.

Open the repository root. Confirm the client can identify the relevant feature guide from [AGENTS.md](../AGENTS.md). If instruction discovery is unavailable, begin the session with “Read AGENTS.md and follow the route for this task.” All procedures work as ordinary Markdown. No client-specific config, skill installer or previous chat is required.

The three finance skills are authored here. The [lock file](../skills-lock.json) tracks only imported skills. Keep project decisions in the shared guides and avoid editing imported references.

Use the [initial plan](archive/master-prompt.md) and [early project context](archive/PROJECT_CONTEXT.md) only to research history.
