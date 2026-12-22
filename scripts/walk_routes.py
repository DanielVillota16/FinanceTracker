"""Walk the same local Markdown links a new session can follow without chat history."""
from pathlib import Path
import re
import sys

# Each step must be linked by the previous document, starting at AGENTS.md.
# The last guide must point to the listed evidence.
ROUTES = {
    "Nequi to review": (["bank-detection.md", "pending-review.md"],
                        ["ConfirmPendingItem.kt", "DatabasePipelineTest.kt"]),
    "Spanish amount": (["voice-input.md"], ["SpokenTransaction.kt", "SpanishVoiceParserTest.kt"]),
    "Room upgrade": (["database-migration.md"], ["Migrations.kt", "MigrationChainTest.kt"]),
    "Android UI check": (["emulator.md"], ["test-emulator.sh", "ReviewFlowTest.kt"]),
    "Resume work": (["work/README.md"], ["03-progress.md", "04-verification.md"]),
    "Signed upgrade": (["finance-release/SKILL.md"], ["releasing.md", "build.gradle.kts"]),
}


def follow(page, suffix):
    links = re.findall(r"\]\(([^)\s]+)\)", page.read_text())
    for link in links:
        path = link.split("#")[0]
        if "://" not in path and ("/" + path).endswith("/" + suffix):
            target = (page.parent / path).resolve()
            if target.is_file() and target.is_relative_to(Path.cwd()):
                return target
    sys.exit(f"Missing route from {page} to {suffix}")


def walk():
    for task, (steps, evidence) in ROUTES.items():
        pages = [Path("AGENTS.md")]
        for step in steps:
            pages.append(follow(pages[-1], step))
        for name in evidence:
            follow(pages[-1], name)
        words = sum(len(page.read_text().split()) for page in pages)
        print(f"OK {task}: {len(pages)} guides, {words} words before evidence")


if __name__ == "__main__":
    walk()
