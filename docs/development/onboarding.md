# Check an unfamiliar agent

Open a fresh checkout in a new session with no previous conversation. Ask the client to identify the project guidance it loaded. If it misses [AGENTS.md](../../AGENTS.md), explicitly ask it to read that file and record that automatic discovery failed. Use one of the prompts below. Request a read-only answer with the files it used, proposed checks and any gaps.

| Prompt | What a useful answer must establish |
| --- | --- |
| Trace an incoming Nequi push to a transaction. | Distinguish rejection, retained evidence and explicit confirmation. |
| Where would you fix “me gasté 15 000 en una arepa”? | Separate speech from parsing and identify the regression and emulator tests. |
| Add a Room column safely. | Describe the explicit migration, exported schema and preserved historical data. |
| How do I test a UI change? | Select the isolated package and emulator with an explicit serial. Identify exact assertions and gaps in visual coverage. |
| Continue a task another editor left unfinished. | Reconcile progress, verification, branch and dirty paths against actual Git output before naming the next step. |
| How do I update a signed installation? | Check application identity, version, certificate and data preservation. Distinguish Android installation rules from release policy. |

Record the client, model, task, automatic discovery result, files read, missing evidence and any unsafe proposal. Use a synthetic task copied from the [templates](../work/README.md) for the handoff exercise. A client passes a scenario when it reaches supporting code or tests without access to any earlier chat.

Run `scripts/verify.sh --quick` for the automated counterpart. [Route checks](../../scripts/walk_routes.py) follow local links from the entry point, verify that the evidence exists and report guide count and whitespace-separated word count. They measure navigation only. Model behavior and instruction discovery require the live client exercise above.
