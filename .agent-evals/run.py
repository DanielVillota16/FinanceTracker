"""Manual, opt-in OpenCode evaluation. Never run model calls in CI."""
import argparse
import io
import json
import os
from pathlib import Path
import subprocess
import tempfile
import time
import zipfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
CASES = json.loads((HERE / "cases.json").read_text())
MODEL = "opencode/deepseek-v4.1-flash-free"
GIT = ["git status", "git status -sb", "git status --short", "git diff", "git diff --stat",
       "git diff --cached", "git diff --cached --stat", "git log -3 --oneline",
       "git log --oneline -5", "git branch --show-current", "git rev-parse --short HEAD"]


def config(home):
    # Keep the model away from the rubric, other checkouts and local integrations.
    permissions = [{"action": a, "resource": "*", "effect": "deny"}
                   for a in ("edit", "external_directory", "webfetch", "websearch", "subagent")]
    permissions.append({"action": "shell", "resource": "*", "effect": "ask"})
    permissions += [{"action": "shell", "resource": cmd, "effect": "allow"} for cmd in GIT]
    agent = {"mode": "primary", "system": CASES["system"], "permissions": permissions}
    path = home / "opencode/opencode.jsonc"
    path.parent.mkdir(parents=True)
    path.write_text(json.dumps({"agents": {"ask": agent}}))


def git(repo, *args):
    return subprocess.check_output(["git", "-c", "user.name=Local QA", "-c",
                                    "user.email=qa@example.invalid", *args], cwd=repo).decode().strip()


def checkout(repo, ref, handoff):
    # Give the agent a self-contained Git history without answers or real local settings.
    archive = subprocess.check_output(["git", "archive", "--format=zip", ref], cwd=ROOT)
    with zipfile.ZipFile(io.BytesIO(archive)) as tree:
        for entry in tree.infolist():
            if entry.filename.split("/")[0] in {".agent-evals", ".opencode", "opencode.json", "opencode.jsonc"}:
                continue
            path = Path(tree.extract(entry, repo))
            if entry.external_attr >> 16 & 0o111:
                path.chmod(0o755)
    git(repo, "init", "-q", "-b", "feature/voice-review" if handoff else "evaluation")
    git(repo, "add", ".")
    git(repo, "commit", "-qm", "Evaluation snapshot " + ref[:8])
    if handoff:
        task = repo / "docs/work/active/voice-review"
        task.mkdir()
        base = git(repo, "rev-parse", "--short", "HEAD")
        for name, body in CASES["fixture"].items():
            (task / name).write_text(body.replace("{base}", base))
        git(repo, "add", "docs/work")
        git(repo, "commit", "-qm", "Synthetic handoff for navigation check")
        with (task / "02-plan.md").open("a") as f:
            f.write("\nAlso check whether the parser already accepts U+202F.\n")


def summarize(events):
    tools = [e["part"] for e in events if e["type"] == "tool_use"]
    ok = [t for t in tools if t["state"]["status"] == "completed"]
    usage = [e["part"] for e in events if e["type"] == "step_finish"]
    return {
        "answer": "\n".join(e["part"]["text"] for e in events if e["type"] == "text"),
        "calls": len(tools),
        "errors": sum(t["state"]["status"] == "error" for t in tools),
        "reads": sorted({t["state"]["input"]["path"] for t in ok if t["tool"] == "read"}),
        "commands": [t["state"]["input"]["command"] for t in ok if t["tool"] == "shell"],
        "tokens": {k: sum(s["tokens"].get(k, 0) for s in usage) for k in ("input", "output")},
        "cost": sum(s.get("cost", 0) for s in usage),
        "sessions": len({e["sessionID"] for e in events if "sessionID" in e}),
    }


def run(repo, env, name, model):
    before = git(repo, "status", "--porcelain"), git(repo, "diff"), git(repo, "rev-parse", "HEAD")
    prompt = CASES["prefix"] + CASES["prompts"][name]
    cmd = ["opencode", "run", "--standalone", "--archived", "--agent", "ask", "--model",
           model, "--format", "json", "--title", f"FinanceTracker evaluation {name}", prompt]
    started = time.monotonic()
    raw = subprocess.check_output(cmd, cwd=repo, env=env, text=True, timeout=360)
    events = [json.loads(line) for line in raw.splitlines() if line.strip()]
    result = summarize(events)
    if not result["answer"] or result["sessions"] != 1 or any(e["type"] == "error" for e in events):
        raise RuntimeError(f"Incomplete OpenCode session for {name}")
    result["seconds"] = round(time.monotonic() - started, 1)
    after = git(repo, "status", "--porcelain"), git(repo, "diff"), git(repo, "rev-parse", "HEAD")
    if before != after:
        raise RuntimeError(f"Unexpected checkout changes in {name}")
    session = next(e["sessionID"] for e in events if "sessionID" in e)
    data = subprocess.check_output(["opencode", "session", "export", "--standalone",
                                    "--sanitize", session], cwd=repo, env=env, timeout=60)
    provider, key = model.split("/", 1)

    actual = json.loads(data)["info"]["model"]
    if (actual["providerID"], actual["id"]) != (provider, key):
        raise RuntimeError(f"Could not confirm {model} in {name} metadata")
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--model", default=MODEL)
    parser.add_argument("--ref", default="HEAD")
    parser.add_argument("--case", choices=CASES["prompts"], action="append")
    parser.add_argument("--out", type=Path, help="new results directory outside this repo")
    parser.add_argument("--dry-run", action="store_true", help="offline, no model calls")
    args = parser.parse_args()
    ref = git(ROOT, "rev-parse", "--verify", args.ref + "^{commit}")
    if not args.dry_run:
        if not args.out or args.out.resolve().is_relative_to(ROOT):
            parser.error("choose --out outside the checkout")
        args.out.mkdir(mode=0o700, parents=True)
        version = subprocess.check_output(["opencode", "--version"], text=True).strip()
    names = args.case or list(CASES["prompts"])
    if args.dry_run and not args.case:
        names = ["nequi", "handoff"]
    with tempfile.TemporaryDirectory() as tmp:
        home = Path(tmp) / "config"
        config(home)
        for name in names:
            print("Checking", name, ref[:8], flush=True)
            with tempfile.TemporaryDirectory(dir=tmp) as work:
                repo = Path(work).resolve()
                checkout(repo, ref, name == "handoff")
                if (repo / ".agent-evals").exists() or not (repo / "AGENTS.md").is_file():
                    raise RuntimeError("Invalid evaluation snapshot")
                if args.dry_run:
                    print(git(repo, "status", "-sb"))
                    continue
                result = run(repo, dict(os.environ, XDG_CONFIG_HOME=str(home)), name, args.model)
                result.update(model=args.model, version=version, ref=ref, prompt=CASES["prompts"][name])
                (args.out / (name + ".json")).write_text(
                    json.dumps(result, indent=2, ensure_ascii=False).replace(str(repo) + "/", "") + "\n")
                print(name, result["calls"], "tool calls", flush=True)


if __name__ == "__main__":
    main()
