"""Exercise the publisher offline with disposable indexes and ZIP markers."""
import shutil
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / ".github/scripts"))
import publish_extensions as pub


class PublisherTests(unittest.TestCase):
    def setUp(self):
        work = tempfile.TemporaryDirectory()
        self.addCleanup(work.cleanup)
        self.root = Path(work.name)
        self.target = self.root / "target"
        self.target.mkdir()
        self.plan = self.root / "plan.json"
        (self.root / "gradle").mkdir()
        shutil.copy(ROOT / "gradle/libs.versions.toml", self.root / "gradle")
        for lang, module in [("zh", "htmlexample"), ("all", "restexample")]:
            folder = self.root / "src" / lang / module
            folder.mkdir(parents=True)
            for file in (ROOT / "example" / lang / module).glob("*"):
                if file.name in {"build.gradle", "sources.json"}:
                    shutil.copy(file, folder)
            icon = Path("res/mipmap-xhdpi/ic_launcher.png")
            (folder / icon.parent).mkdir(parents=True)
            shutil.copyfile(ROOT / "example" / lang / module / icon, folder / icon)
            (folder / "changelog.md").write_text(f"> Info\n{module}\n> Update\n首次發布", encoding="utf-8")
        self.sources = self.root / "src/all/restexample/sources.json"
        self.gradle = self.sources.with_name("build.gradle")
        for filename in ("index.json", "index.min.json"):
            pub.write_json(self.target / filename, [])
        (self.target / "README.md").write_text("# Demo", encoding="utf-8")

    def prepare(self, selection="all"):
        plan = pub.make_plan(self.root, self.target, selection, None)
        pub.write_json(self.plan, plan)
        for item in plan["buildMatrix"]["include"]:
            (self.root / item["apk"]).write_bytes(b"PK00")
        return plan["buildMatrix"]["include"]

    def stage(self):
        pub.stage_release(self.root, self.target, self.root, self.plan, self.root / "manifest.json", self.root / "notes")
        pub.verify_staged(self.root, self.target, self.plan)
        self.assertEqual((self.target / "README.md").read_bytes(), b"# Demo")

    def test_initial_update_and_preserved_ids(self):
        self.assertCountEqual([m["lang"] for m in self.prepare()], ["zh", "all"])
        self.stage()
        index, _ = pub.target_entries(self.target)
        self.assertCountEqual([len(e["sources"]) for e in index], [1, 2])
        with self.assertRaisesRegex(pub.PublisherError, "小於或等於"):
            self.prepare()
        sources = pub.load_json(self.sources)
        sources.append(dict(sources[0], id="1234", lang="ja"))
        pub.write_json(self.sources, sources)
        with self.assertRaises(pub.PublisherError):
            self.prepare()
        first = self.gradle.read_text(encoding="utf-8")
        self.gradle.write_text(first.replace("extVersionCode = 1", "extVersionCode = 2"), encoding="utf-8")
        self.assertEqual(len(self.prepare("restexample")), 1)
        self.stage()
        updated = next(entry for entry in pub.target_entries(self.target)[0] if entry["lang"] == "all")
        self.assertEqual(updated["sources"], sources)
        sources[0]["id"] = "9876"
        pub.write_json(self.sources, sources)
        self.gradle.write_text(first.replace("extVersionCode = 1", "extVersionCode = 3"), encoding="utf-8")
        with self.assertRaisesRegex(pub.PublisherError, "cannot remove or reassign"):
            self.prepare("all/restexample")

    def test_only_next_version_is_accepted_and_gradle_is_never_edited(self):
        first = self.gradle.read_text(encoding="utf-8")
        self.gradle.write_text(first.replace("extVersionCode = 1", "extVersionCode = 2"), encoding="utf-8")
        with self.assertRaisesRegex(pub.PublisherError, "新書源必須從 1 開始"):
            self.prepare("restexample")
        self.assertFalse(self.plan.exists())
        self.gradle.write_text(first, encoding="utf-8")
        self.prepare()
        self.stage()
        index, _ = pub.target_entries(self.target)
        entry = next(e for e in index if e["lang"] == "all")
        entry.update(code=5, version="1.4.5")
        for name in ("index.json", "index.min.json"):
            pub.write_json(self.target / name, index)

        for code, reason in [(4, "小於或等於"), (5, "小於或等於"), (6, None), (7, "高超過 1")]:
            with self.subTest(code=code):
                self.gradle.write_text(first.replace("extVersionCode = 1", f"extVersionCode = {code}"), encoding="utf-8")
                original = self.gradle.read_bytes()
                if reason:
                    with self.assertRaisesRegex(pub.PublisherError, reason) as failure:
                        self.prepare("restexample")
                    self.assertIn(f"目前 5，提交 {code}，只接受 extVersionCode = 6", str(failure.exception))
                else:
                    self.assertEqual(len(self.prepare("all/restexample")), 1)
                    with self.assertRaisesRegex(pub.PublisherError, "htmlexample/build.gradle"):
                        self.prepare("all")
                self.assertEqual(self.gradle.read_bytes(), original)

    def test_selection_and_legacy_tags(self):
        meta = pub.parse_module_metadata(self.root, "htmlexample")
        releases = {"demo-v1.4.9": {"name": "Demo v1.4.9", "assets": [{"name": "tachiyomi-zh.htmlexample-v1.4.9.apk"}]}}
        self.assertEqual(pub.release_labels(meta, releases, "Demo"), ("demo-v1.6.1", "Demo v1.6.1"))
        self.assertEqual(pub.release_labels(meta, {}, "Demo"), ("zh.htmlexample-v1.6.1", "Demo v1.6.1"))
        other = self.root / "src/en/htmlexample"
        other.mkdir(parents=True)
        (other / "build.gradle").touch()
        with self.assertRaisesRegex(pub.PublisherError, "en/htmlexample, zh/htmlexample"):
            pub.select_modules(self.root, "htmlexample")
        self.assertEqual(pub.select_modules(self.root, "zh/htmlexample"), [("zh", "htmlexample")])
        with self.assertRaisesRegex(pub.PublisherError, "Available choices"):
            pub.select_modules(self.root, "unknown")

    def test_changed_subscription_cancels_staging_before_first_copy(self):
        self.prepare()
        last = pub.load_json(self.plan)["actions"][-1]["metadata"]
        meta = pub.ModuleMetadata(**last)
        index = [{"pkg": meta.package_name, "lang": meta.lang, "sources": meta.sources,
                  "code": 1, "version": meta.version}]
        for filename in ("index.json", "index.min.json"):
            pub.write_json(self.target / filename, index)
        with self.assertRaisesRegex(pub.PublisherError, "小於或等於"):
            self.stage()
        self.assertFalse((self.target / "apk").exists())
        self.assertFalse((self.root / "manifest.json").exists())
        self.assertEqual(pub.target_entries(self.target)[0], index)

    def test_changelog_is_read_from_the_module_directory(self):
        self.prepare()
        for action in pub.load_json(self.plan)["actions"]:
            self.assertEqual(action["changelog"], f"> Info\n{action['module']}\n> Update\n首次發布")

        path = self.sources.with_name("changelog.md")
        path.unlink()
        with self.assertRaisesRegex(pub.PublisherError, "Missing changelog"):
            self.prepare()
        path.write_text("> Info\nOnly one section", encoding="utf-8")
        with self.assertRaisesRegex(pub.PublisherError, "Changelog must contain"):
            self.prepare()

    def test_duplicate_invalid_and_changed_ids(self):
        sources = pub.load_json(self.sources)
        self.prepare()
        for bad in [sources[0]["id"], "0", str(2**63), 123, "4835590953904973601"]:
            with self.subTest(bad=bad), self.assertRaises(pub.PublisherError):
                pub.write_json(self.sources, [sources[0], dict(sources[1], id=bad)])
                self.prepare()
        pub.write_json(self.sources, [sources[0], dict(sources[1], id="456")])
        with self.assertRaises(pub.PublisherError):
            self.stage()
