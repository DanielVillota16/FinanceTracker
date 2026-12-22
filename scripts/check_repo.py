"""Offline repository checks. Run via scripts/verify.sh from any directory."""
from collections import Counter
from pathlib import Path
import re
import subprocess
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]


def guides():
    yield from map(Path, ["AGENTS.md", "README.md", "CONTRIBUTING.md"])
    yield from Path("docs").rglob("*.md")
    yield from Path(".agents/workflows").glob("*.md")
    yield from Path(".agents/skills").glob("finance-*/SKILL.md")


def docs():
    if len(Path("AGENTS.md").read_text().splitlines()) > 60:
        yield "AGENTS.md exceeds 60 lines. Move detail into a linked guide."
    for page in guides():
        body = page.read_text()
        if page.name == "SKILL.md" and not body.startswith(
            f"---\nname: {page.parent.name}\ndescription: "
        ):
            yield f"{page}: check skill metadata and directory name"
        for link in re.findall(r"\]\(([^)\s]+)\)", body):
            if link.startswith(("https://", "http://", "#", "mailto:")):
                continue
            target = (page.parent / link.split("#")[0]).resolve()
            if not target.is_relative_to(ROOT) or not target.exists():
                yield f"{page}: broken local link {link}"


def strings(folder):
    values = {}
    for file in folder.glob("*.xml"):
        for node in ET.parse(file).getroot():
            if node.tag not in ("string", "plurals", "string-array") or node.get("translatable") == "false":
                continue
            items = [node] if node.tag == "string" else list(node)
            for index, item in enumerate(items):
                key = (node.tag, node.attrib["name"], item.get("quantity", str(index)))
                text = "".join(item.itertext()).replace("%%", "")
                # Compare argument positions and types, allowing translation reordering.
                args = re.findall(r"%(\d+\$)?[-#+ 0,(<]*\d*(?:\.\d+)?([tT]?[a-zA-Z])", text)
                if key in values:
                    raise ValueError(f"{file}: duplicate resource {key}")
                values[key] = Counter((pos or f"{i}$", kind) for i, (pos, kind) in enumerate(args, 1))
    return values


def resources():
    res = Path("app/src/main/res")
    en, es = strings(res / "values"), strings(res / "values-es")
    for key in sorted(en.keys() | es.keys()):
        if en.get(key) != es.get(key):
            yield f"EN/ES resource or format mismatch: {key}"


def secrets():
    # Check tracked and new non-ignored files. Never print matched contents.
    blocked = {"local.properties", "google-services.json", "finance-tracker-prompt.md", ".env"}
    token = re.compile(
        rb"-----BEGIN (?:[A-Z0-9 ]+ )?PRIVATE KEY-----|sb_secret_[A-Za-z0-9_-]{16,}"
        rb"|(?:gh[pousr]_|github_pat_)[A-Za-z0-9_]{30,}|eyJ[\w-]{12,}\.[\w-]{8,}\.[\w-]{8,}"
        rb"|(?:RELEASE_(?:STORE|KEY)_PASSWORD|SUPABASE_SERVICE_ROLE_KEY)\s*=\s*\S+"
    )
    tracked = subprocess.check_output(["git", "ls-files", "--cached", "--others", "--exclude-standard", "-z"]).decode().split("\0")
    for name in filter(None, tracked):
        path = Path(name)
        if path.name in blocked or path.suffix.lower() in {".keystore", ".jks", ".p12", ".apk", ".aab"}:
            yield f"Private file or build artifact visible to Git: {path}"
        elif not path.is_symlink() and path.is_file() and token.search(path.read_bytes()):
            yield f"Possible credential in {path}. Inspect privately."


if __name__ == "__main__":
    if Path.cwd() != ROOT:
        sys.exit("Run from the repository root.")
    checks = {"docs": docs, "resources": resources, "secrets": secrets}
    for name in sys.argv[1:]:
        issues = list(checks[name]())
        if issues:
            sys.exit("\n".join(issues))
        print(f"OK {name}")
