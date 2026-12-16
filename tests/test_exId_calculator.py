import json
import subprocess
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SCRIPTS = ROOT / ".github/scripts"
sys.path.insert(0, str(SCRIPTS))

from exId_calculator import generate_id


class SourceIdTests(unittest.TestCase):
    def test_jvm_reference_vectors(self):
        # Verified with Java MessageDigest, Locale.ROOT lowercase, and the
        # byte-shift loop from the pinned HttpSource linked in the calculator.
        cases = [
            ("嬉皮漫畫", "zh", 1, 10879178251255350),
            ("MangaDex", "en", 1, 2499283573021220255),
            ("MangaDex", "en", 2, 2126524715004219874),
            ("MangaDex", "EN", 1, 8319995576429917346),
            ("İSTANBUL", "tr", 1, 6454847383414924560),
            ("ΟΣ", "el", 1, 5031688701255768689),
            (" 名稱 ", "zh", 1, 1092573232995086210),
            ("MangaDex", "en", -(2**31), 4455706205978044499),
        ]
        for name, lang, version, expected in cases:
            with self.subTest(name=name, lang=lang, version=version):
                self.assertEqual(generate_id(name, lang, version), expected)

    def test_name_case_is_insensitive(self):
        self.assertEqual(generate_id("MangaDex", "en"), generate_id("mangadex", "en"))

    def test_invalid_input(self):
        for args in [("", "zh"), ("  ", "zh"), ("Source", ""),
                     ("Source", "zh", 2**31), ("Source", "zh", -(2**31) - 1),
                     ("Source", "zh", True), ("Source", "zh", 1.5)]:
            with self.subTest(args=args), self.assertRaises(ValueError):
                generate_id(*args)

    def run_cli(self, *args, input=None):
        return subprocess.run(
            [sys.executable, str(SCRIPTS / "exId_calculator.py"), *args],
            input=input, capture_output=True, text=True, encoding="utf-8", timeout=10,
        )

    def test_cli_chinese_output(self):
        result = self.run_cli("--name", "嬉皮漫畫", "--lang", "zh")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("Hash input: 嬉皮漫畫/zh/1", result.stdout)
        self.assertIn("override val id: Long = 10879178251255350L", result.stdout)

    def test_interactive_utf8(self):
        result = self.run_cli(input="嬉皮漫畫\nzh\n\n")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("Source ID: 10879178251255350", result.stdout)

    def test_cli_explicit_version(self):
        result = self.run_cli("--name", "MangaDex", "--lang", "en", "--version-id", "2")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("Source ID: 2126524715004219874", result.stdout)

    def test_cli_rejects_missing_or_invalid_values(self):
        for args in [("--name", "Source"), ("old.package.name",),
                     ("--name", "Source", "--lang", "zh", "--version-id", "2147483648"),
                     ("--name", "Source", "--lang", "zh", "--version-id", "no")]:
            with self.subTest(args=args):
                result = self.run_cli(*args)
                self.assertEqual(result.returncode, 2)
                self.assertNotIn("Source ID:", result.stdout)
                self.assertNotIn("Traceback", result.stderr)

    def test_factory_and_published_override(self):
        result = self.run_cli("--name", "MangaDex", "--lang", "zh", "--lang", "en",
                              "--base-url", "https://example.org/{lang}")
        sources = json.loads(result.stdout)
        self.assertEqual([s["lang"] for s in sources], ["zh", "en"])
        self.assertEqual(sources[1]["baseUrl"], "https://example.org/en")
        self.assertEqual(sources[1]["id"], "2499283573021220255")
        self.assertNotEqual(sources[0]["id"], sources[1]["id"])
        result = self.run_cli("--name", "MangaDex", "--lang", "en", "--published-id", "123")
        self.assertIn("Gradle: extId = 123", result.stdout)
        self.assertIn("Default ID: 2499283573021220255", result.stdout)
        self.assertEqual(self.run_cli("--name", "x", "--lang", "zh", "--lang", "zh").returncode, 2)

    def test_interactive_eof(self):
        result = self.run_cli(input="")
        self.assertEqual(result.returncode, 2)
        self.assertNotIn("Traceback", result.stderr)


if __name__ == "__main__":
    unittest.main()
