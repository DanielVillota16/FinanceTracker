"""Exercise navigation and drift checks in a disposable source tree."""
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory
import unittest
import shutil


class IndexTest(unittest.TestCase):
    def test_lookup_and_drift(self):
        with TemporaryDirectory() as temp:
            root = Path(temp)
            (root / "scripts").mkdir()

            def put(path, content):
                file = root / path
                file.parent.mkdir(parents=True, exist_ok=True)
                file.write_text(content)

            def run(*args, ok=True):
                result = subprocess.run([sys.executable, "scripts/index.py", *args], cwd=root,
                                        capture_output=True, text=True)
                self.assertEqual(result.returncode == 0, ok, result.stderr)
                return result.stdout + result.stderr

            shutil.copy(Path(__file__).with_name("index.py"), root / "scripts")
            put("app/src/main/java/Phrase.kt", "// class FalseHit\nobject Parser\n")
            put("app/src/test/java/ParserTest.kt",
                "class ParserTest {\n @Test\n fun `reads spaces`() {}\n}\n")
            put("app/schemas/demo/5.json", '{"version":5,"database":{"version":5,"entities":[]}}')
            put("docs/development/coverage.md", "| Spaces | `ParserTest.reads spaces` | Grouping |")
            run("--write")
            run()
            self.assertIn("Phrase.kt:2: Parser", run("--symbol", "Parser"))
            self.assertIn("No indexed matches", run("--symbol", "FalseHit", ok=False))
            self.assertIn("ParserTest.reads spaces", run("--tests", "spaces"))
            put("app/src/main/java/Phrase.kt", "object AnotherParser\n")
            self.assertIn("Stale symbols.md", run(ok=False))
            put("docs/development/coverage.md", "| Spaces | `ParserTest.missing` | Grouping |")
            self.assertIn("Unknown test", run("--coverage", ok=False))


if __name__ == "__main__":
    unittest.main()
