#!/usr/bin/env python3
"""Check the shared source and example layout from the tachiyomi-extension skill."""

import argparse
import re
import subprocess
from collections import defaultdict
from pathlib import Path

import publish_extensions as pub
from pr_feedback import Problem, report
from pr_scope import scope_problems

ROOT = Path(__file__).resolve().parents[2]
DENSITIES = ("mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi")
MODULE_FILES = {
    "AndroidManifest.xml", "changelog.md", "UPSTREAM.md", "res/values/public.xml",
    "LICENSE", "LICENSE.txt", "LICENSE.md", "NOTICE", "NOTICE.txt", "NOTICE.md",
}
OPTIONAL = {
    "Filter.kt", "HtmlParser.kt", "Preferences.kt", "api/ApiResponse.kt",
    "language/Translate.kt", "special/TokenProvider.kt", "special/RuntimePlatform.kt",
}
FEATURE = re.compile(r"(?:api/dto/[A-Z][A-Za-z0-9]*|interceptor/[A-Z][a-zA-Z0-9]*Interceptor)\.kt")
TEST_CONFIG = re.compile(r"\b(?:(?:androidTest|test)(?:Implementation|RuntimeOnly|CompileOnly|Api)|sourceSets\.test)\b")
TREE = "skills/tachiyomi-extension/references/file-tree.md"


def git(*args: str) -> str:
    return subprocess.check_output(["git", *args], cwd=ROOT).decode("utf-8")


def check_module(folder: Path, files: set[str], errors: list[Problem]) -> list[dict]:
    group, lang, name = folder.parts
    build = folder / "build.gradle"
    if "build.gradle" not in files:
        errors.append(Problem(str(build), "缺少模組入口", "在語言與來源目錄下建立 build.gradle"))
        return []
    metadata = pub.parse_module_metadata(ROOT, name, lang, collection=group)
    gradle = (ROOT / build).read_text(encoding="utf-8")
    entry = re.search(r"""(?m)^[ \t]*extClass\s*=\s*['"]\.([A-Z][a-zA-Z0-9]*)['"][ \t]*$""", gradle)
    if not entry or (lang == "all" and not entry[1].endswith("Factory")):
        suffix = "Factory" if lang == "all" else ""
        errors.append(Problem(str(build), "extClass 格式錯誤", f"入口請使用 '.<SourceName>{suffix}'"))
        return []
    source = entry[1].removesuffix("Factory") if lang == "all" else entry[1]
    prefix = f"src/eu/kanade/tachiyomi/extension/{lang}/{name}/"
    required = {"build.gradle", prefix + "Constants.kt", prefix + "api/ApiRepo.kt",
                prefix + source + ".kt", prefix + entry[1] + ".kt"}
    required.update(f"res/mipmap-{density}/ic_launcher.png" for density in DENSITIES)
    if lang == "all":
        required.add("sources.json")
    if group == "src" or "changelog.md" in files:
        try:
            pub.changelog_body(ROOT, metadata, collection=group)
        except pub.PublisherError:
            errors.append(Problem(str(folder / "changelog.md"), "更新紀錄缺失或內容不完整",
                                  "在 build.gradle 旁建立 changelog.md，依序填寫 > Info 和 > Update"))
    for missing in sorted(required - files):
        errors.append(Problem(str(build), f"缺少 {missing}", f"請在 {folder} 下補齊此檔案"))

    for rel in sorted(files):
        path = folder / rel
        if rel.startswith("tests/"):
            continue  # Changes to maintainer fixtures are checked against the PR base.
        if not (ROOT / path).stat().st_size:
            errors.append(Problem(str(path), "檔案是空的", "補上實作或移除不需要的檔案"))
        if rel.startswith(prefix):
            part = rel[len(prefix):]
            if rel not in required and part not in OPTIONAL and not FEATURE.fullmatch(part):
                hint = f"請依 {TREE} 的固定路徑放置檔案"
                if path.name == "Translate.kt":
                    hint = "請移到 language/Translate.kt 並修正 package"
                elif path.name == "ApiRepo.kt":
                    hint = "請移到 api/ApiRepo.kt 並修正 package"
                errors.append(Problem(str(path), f"書源結構不接受 {part}", hint))
                continue
            code = (ROOT / path).read_text(encoding="utf-8")
            package = ".".join(Path(rel).parent.parts[1:])
            if not re.search(rf"(?m)^package\s+{re.escape(package)}\s*$", code):
                line = next((i for i, s in enumerate(code.splitlines(), 1) if s.startswith("package ")), 1)
                errors.append(Problem(str(path), "package 與目錄不一致", f"請使用 package {package}", line))
            if path.stem in {source, entry[1]} and not re.search(rf"\bclass\s+{path.stem}\b", code):
                errors.append(Problem(str(path), "找不到對應的類別", f"確認類別名是 {path.stem} 並核對 extClass"))
        elif rel not in required and rel not in MODULE_FILES and not rel.startswith("assets/"):
            errors.append(Problem(str(path), "書源目錄包含未定義的檔案", f"請移除或依 {TREE} 調整路徑"))
    return metadata.sources


def check_contributions(base: str, errors: list[Problem]) -> None:
    # Treat a rename as deletion plus addition so both paths must be allowed.
    changed = git("diff", "--no-renames", "--name-only", "-z", base, "--").split("\0")
    paths = list(filter(None, changed))
    errors.extend(scope_problems(paths))
    for path in paths:
        if re.match(r"^(src|example)/[^/]+/[^/]+/tests/", path):
            errors.append(Problem(path, "書源 PR 包含測試檔或樣本", "請將該變更移出 PR，在 PR 內說明驗證結果"))
        elif path.endswith("/build.gradle"):
            diff = git("diff", "-U0", base, "--", path)
            if any(line.startswith("+") and TEST_CONFIG.search(line[1:]) for line in diff.splitlines()):
                errors.append(Problem(path, "新增了測試依賴或測試目錄設定", "請移除新增的測試設定，保留既有設定"))


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--base", help="PR base commit for contributor-only checks")
    args = parser.parse_args()
    errors = []
    modules = defaultdict(set)
    if git("ls-files", "--cached", "--", ":(top,icase)tests"):
        errors.append(Problem("tests/", "根目錄 tests/ 不可提交", "請移除根目錄的測試檔，保留書源模組既有測試"))
    paths = git("ls-files", "-z", "--cached", "--others", "--exclude-standard", "--", "src", "example", "lib", "core")
    for item in filter(None, paths.split("\0")):
        path = Path(item)
        if (ROOT / path).is_symlink():
            errors.append(Problem(item, "模組內含符號連結", "請直接放入需要的檔案"))
            continue
        if not (ROOT / path).is_file():
            continue
        if path.parts[0] in {"lib", "core"}:
            folder = Path(*path.parts[:2]) if path.parts[0] == "lib" else Path("core")
            if not (ROOT / folder / "build.gradle.kts").is_file():
                errors.append(Problem(str(folder), "Gradle 無法載入共用庫", "請在庫根目錄補上 build.gradle.kts"))
        elif len(path.parts) < 4:
            errors.append(Problem(item, "缺少語言或來源目錄", "請使用 <lang>/<module>/ 目錄結構"))
        else:
            modules[Path(*path.parts[:3])].add(Path(*path.parts[3:]).as_posix())

    owners = {}
    for folder, files in sorted(modules.items()):
        try:
            for source in check_module(folder, files, errors):
                previous = owners.setdefault(source["id"], folder)
                if previous != folder:
                    origin = "sources.json" if folder.parts[1] == "all" else "build.gradle"
                    errors.append(Problem(str(folder / origin), f"ID {source['id']} 已由 {previous} 使用",
                                          "請核對上游 ID 或為新書源計算唯一 ID，保留已發布的 ID"))
        except (pub.PublisherError, OSError, UnicodeError) as exc:
            message = str(exc).replace("\\", "/").replace(ROOT.as_posix() + "/", "")
            path = folder / ("sources.json" if "sources.json" in message else "build.gradle")
            message = message.removeprefix(path.as_posix() + ": ")
            hint = "每種語言需各有一筆 id、lang、name 和 baseUrl，id 用十進位字串" if path.name == "sources.json" else "請對照 skills/tachiyomi-extension/references/modules.md 修正模組資料"
            errors.append(Problem(path.as_posix(), message, hint))
    if args.base:
        check_contributions(args.base, errors)
    if errors:
        return report("書源架構", errors)
    print(f"Structure OK: {len(modules)} modules, {len(owners)} source IDs")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
