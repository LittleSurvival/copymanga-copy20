#!/usr/bin/env python3
"""Plan and stage extension releases for the publication repository."""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import shutil
import sys
import tomllib
from dataclasses import asdict, dataclass
from pathlib import Path
from typing import Any


class PublisherError(RuntimeError):
    pass


@dataclass(frozen=True)
class ModuleMetadata:
    module: str
    sources: list[dict[str, str]]
    extension_name: str
    lang: str
    version_code: int
    nsfw: bool
    api_version: str = "1.6"

    @property
    def package_name(self) -> str:
        return f"eu.kanade.tachiyomi.extension.{self.lang}.{self.module}"

    @property
    def version(self) -> str:
        return f"{self.api_version}.{self.version_code}"

    @property
    def apk_name(self) -> str:
        return f"tachiyomi-{self.lang}.{self.module}-v{self.version}.apk"


STRING_FIELDS = {
    "extName": "extension_name",
    "extLang": "lang",
}


def load_json(path: Path) -> Any:
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        raise PublisherError(f"Cannot read JSON {path}: {exc}") from exc


def write_json(path: Path, value: Any) -> None:
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")


def parse_module_metadata(source_root: Path, module: str, lang: str = "zh", *, collection: str = "src") -> ModuleMetadata:
    catalog_path = source_root / "gradle" / "libs.versions.toml"
    try:
        api_version = tomllib.loads(catalog_path.read_text(encoding="utf-8"))["versions"]["extensionApi"]
    except (OSError, KeyError, tomllib.TOMLDecodeError) as exc:
        raise PublisherError(f"Cannot read extension API version from {catalog_path}") from exc
    if api_version != "1.6":
        raise PublisherError(f"Unsupported extension API version: {api_version}")
    if not re.fullmatch(r"[a-z0-9]+", module) or not re.fullmatch(r"[a-z]{2}|all", lang):
        raise PublisherError("Invalid language or module directory")
    path = source_root / collection / lang / module / "build.gradle"
    try:
        text = path.read_text(encoding="utf-8")
    except OSError as exc:
        raise PublisherError(f"Cannot read module metadata {path}: {exc}") from exc

    match = re.search(r"(?ms)^ext\s*\{(?P<body>.*?)^\}", text)
    if not match:
        raise PublisherError(f"Missing ext block in {path}")
    body = match.group("body")

    def value(name: str) -> str:
        field = re.search(rf"(?m)^\s*{re.escape(name)}\s*=\s*(.+?)\s*$", body)
        if not field:
            raise PublisherError(f"Missing {name} in {path}")
        return field.group(1).strip()

    def literal(gradle_name: str) -> str:
        raw = value(gradle_name)
        if len(raw) < 2 or raw[0] not in "\"'" or raw[-1] != raw[0]:
            raise PublisherError(f"{gradle_name} must be a quoted literal in {path}")
        return raw[1:-1]

    values = {field: literal(key) for key, field in STRING_FIELDS.items()}
    if values["lang"] != lang:
        raise PublisherError(f"{path}: extLang differs from module directory")
    manifest = path.with_name("sources.json")
    identity_file = manifest if lang == "all" else path
    if lang == "all":
        sources = load_json(manifest)
    else:
        if manifest.exists():
            raise PublisherError(f"{path}: sources.json requires a multilingual module")
        sources = [{"id": value("extId").removesuffix("L"), "lang": lang,
                    "name": literal("extAppName"), "baseUrl": literal("extBaseUrl")}]
    if not isinstance(sources, list) or not sources:
        raise PublisherError(f"{identity_file}: provide a non-empty list of sources")
    for source in sources:
        if (not isinstance(source, dict) or set(source) != {"id", "lang", "name", "baseUrl"}
                or not all(isinstance(v, str) and v.strip() for v in source.values())
                or not re.fullmatch(r"[1-9][0-9]{0,18}", source["id"]) or int(source["id"]) >= 2**63
                or not re.fullmatch(r"[a-z]{2}(-[A-Za-z0-9]+)*", source["lang"])
                or not re.match(r"https?://[^/\s]+", source["baseUrl"])):
            raise PublisherError(f"{identity_file}: check the positive Long ID, language, name and HTTP(S) base URL")
    if len({s["id"] for s in sources}) != len(sources):
        raise PublisherError(f"{identity_file}: duplicate source ID")
    if lang == "all" and len({s["lang"] for s in sources}) < 2:
        raise PublisherError(f"{identity_file}: expected at least two languages")
    version_code = value("extVersionCode")
    nsfw = value("isNsfw").lower()
    if not re.fullmatch(r"0|[1-9][0-9]*", version_code):
        raise PublisherError(f"{path}: extVersionCode must be a decimal integer")
    if nsfw not in {"true", "false"}:
        raise PublisherError(f"{path}: isNsfw must be true or false")

    return ModuleMetadata(
        module=module,
        sources=sources,
        version_code=int(version_code),
        nsfw=nsfw == "true",
        api_version=api_version,
        **values,
    )


def changelog_body(source_root: Path, metadata: ModuleMetadata, *, collection: str = "src") -> str:
    path = source_root / collection / metadata.lang / metadata.module / "changelog.md"
    try:
        body = path.read_text(encoding="utf-8").strip()
    except OSError as exc:
        raise PublisherError(f"Missing changelog {path}") from exc
    if not body:
        raise PublisherError(f"Changelog is empty: {path}")
    section_pattern = re.compile(r"(?ms)^> (?P<name>Info|Update)\s*$\n(?P<body>.*?)(?=^> (?:Info|Update)\s*$|\Z)")
    sections = list(section_pattern.finditer(body))
    section_names = [section.group("name") for section in sections]
    if section_names != ["Info", "Update"]:
        raise PublisherError(f"Changelog must contain '> Info' followed by '> Update': {path}")
    for section in sections:
        if not section.group("body").strip():
            raise PublisherError(f"Changelog section '> {section.group('name')}' is empty: {path}")
    return body


def flatten_releases(path: Path | None) -> dict[str, dict[str, Any]]:
    if path is None or not path.exists():
        return {}
    raw = load_json(path)
    if raw and isinstance(raw, list) and isinstance(raw[0], list):
        releases = [release for page in raw for release in page]
    elif isinstance(raw, list):
        releases = raw
    else:
        raise PublisherError("Releases JSON must be an array or an array of pages")
    return {release["tag_name"]: release for release in releases if "tag_name" in release}


def target_entries(target_root: Path) -> tuple[list[dict[str, Any]], dict[str, dict[str, Any]]]:
    index = load_json(target_root / "index.min.json")
    full_index = load_json(target_root / "index.json")
    if not isinstance(index, list):
        raise PublisherError("Target index.min.json must contain an array")
    if index != full_index:
        raise PublisherError("Target index.json and index.min.json are not semantically identical")
    by_package = {entry.get("pkg"): entry for entry in index if isinstance(entry, dict)}
    if len(by_package) != len(index) or not all(by_package):
        raise PublisherError("Subscription index contains missing or duplicate package names")
    return index, by_package


def validate_sources(metadata: ModuleMetadata, entries: dict[str, dict[str, Any]]) -> None:
    expected = {s["id"]: s["lang"] for s in metadata.sources}
    for package, entry in entries.items():
        existing = entry.get("sources", [])
        actual = {str(s["id"]): s["lang"] for s in existing}
        if package != metadata.package_name:
            if expected.keys() & actual.keys():
                raise PublisherError(f"{metadata.module}: source ID already belongs to {package}")
            continue
        if (entry.get("lang") != metadata.lang or not actual or len(actual) != len(existing)
                or not actual.items() <= expected.items()):
            raise PublisherError(f"{metadata.module}: cannot remove or reassign published source IDs")


def select_modules(source_root: Path, selection: str) -> list[tuple[str, str]]:
    paths = sorted((p.parent.parent.name, p.parent.name) for p in (source_root / "src").glob("*/*/build.gradle"))
    selection = selection.strip()
    if not paths:
        raise PublisherError("No sources found under src/<lang>/<module>/build.gradle")
    if selection == "all":
        return paths
    matches = [(lang, name) for lang, name in paths if selection in {name, f"{lang}/{name}"}]
    if len(matches) != 1:
        choices = ", ".join(f"{lang}/{name}" for lang, name in matches or paths)
        raise PublisherError(f"Specify one source as lang/module. Available choices: {choices}")
    return matches


def check_version(metadata: ModuleMetadata, entry: dict | None) -> None:
    current = entry.get("code") if entry is not None else 0
    if entry is not None and (type(current) is not int or current < 1):
        raise PublisherError(f"{metadata.package_name}: invalid code in the subscription index")
    submitted = metadata.version_code
    if submitted == current + 1:
        return
    if entry is None:
        reason = "新書源必須從 1 開始"
    elif submitted <= current:
        reason = "提交版號小於或等於已發布版號"
    else:
        reason = "跳號，提交版號比已發布版號高超過 1"
    raise PublisherError(
        f"src/{metadata.lang}/{metadata.module}/build.gradle — {reason}。"
        f"目前 {current}，提交 {submitted}，只接受 extVersionCode = {current + 1}"
    )


def release_labels(metadata: ModuleMetadata, releases: dict[str, dict], title: str) -> tuple[str, str]:
    # Keep each package's established tag convention without a module registry.
    prefix = f"tachiyomi-{metadata.lang}.{metadata.module}-v"
    for tag, release in releases.items():
        for asset in release.get("assets", []):
            name = asset.get("name", "")
            if not name.startswith(prefix) or not name.endswith(".apk"):
                continue
            previous = name[len(prefix):-4]
            if not re.fullmatch(r"\d+\.\d+\.\d+", previous) or not tag.endswith(f"v{previous}"):
                continue
            new_tag = tag.removesuffix(previous) + metadata.version
            old_title = release.get("name") or ""
            new_title = old_title.replace(f"v{previous}", f"v{metadata.version}") if f"v{previous}" in old_title else f"{title} v{metadata.version}"
            return new_tag, new_title
    return f"{metadata.lang}.{metadata.module}-v{metadata.version}", f"{title} v{metadata.version}"


def make_plan(
    source_root: Path,
    target_root: Path,
    selected_module: str,
    releases_path: Path | None,
) -> dict[str, Any]:
    _, entries = target_entries(target_root)
    selected = select_modules(source_root, selected_module)
    modules = [parse_module_metadata(source_root, name, lang) for lang, name in selected]
    errors = []
    for metadata in modules:
        try:
            check_version(metadata, entries.get(metadata.package_name))
        except PublisherError as exc:
            errors.append(str(exc))
    if errors:
        raise PublisherError("已取消整批發布，未修改版號或建立 APK。\n" + "\n".join(errors))

    releases = flatten_releases(releases_path)
    actions = []
    planned_ids = set()
    planned_tags = set()
    for metadata in modules:
        module = metadata.module
        ids = {s["id"] for s in metadata.sources}
        if planned_ids & ids:
            raise PublisherError(f"{module}: source ID duplicated in release plan")
        planned_ids.update(ids)
        validate_sources(metadata, entries)
        entry = entries.get(metadata.package_name)
        title = metadata.extension_name if metadata.lang == "all" else metadata.sources[0]["name"]
        tag, release_name = release_labels(metadata, releases, title)
        if tag in releases or tag in planned_tags or not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9._-]*", tag):
            raise PublisherError(f"{module}: duplicate or invalid release tag {tag}")
        planned_tags.add(tag)
        actions.append({
            "module": module,
            "targetCode": entry["code"] if entry else 0,
            "targetVersion": entry["version"] if entry else None,
            "metadata": asdict(metadata),
            "apk": metadata.apk_name,
            "tag": tag,
            "releaseName": release_name,
            "changelog": changelog_body(source_root, metadata),
        })

    builds = [{"module": m.module, "lang": m.lang, "apk": m.apk_name} for m in modules]
    return {"actions": actions, "buildMatrix": {"include": builds}}


def verify_apk_file(path: Path) -> None:
    if not path.is_file() or path.stat().st_size < 4:
        raise PublisherError(f"APK is missing or empty: {path}")
    if path.read_bytes()[:2] != b"PK":
        raise PublisherError(f"APK does not have a ZIP header: {path}")


def publication_icon(source_root: Path, metadata: ModuleMetadata) -> Path:
    # Match the 96 px launcher image used by the original subscription.
    path = source_root / "src" / metadata.lang / metadata.module / "res/mipmap-xhdpi/ic_launcher.png"
    if not path.is_file() or not path.read_bytes().startswith(b"\x89PNG\r\n\x1a\n"):
        raise PublisherError(f"Missing or invalid xhdpi launcher icon: {path}")
    return path


def stage_release(
    source_root: Path,
    target_root: Path,
    built_apks: Path,
    plan_path: Path,
    release_manifest_path: Path,
    notes_dir: Path,
) -> None:
    plan = load_json(plan_path)
    index, entries = target_entries(target_root)
    # Recheck the entire selection before replacing any package in the checkout.
    pending = []
    for action in plan["actions"]:
        metadata = parse_module_metadata(source_root, action["module"], action["metadata"]["lang"])
        if asdict(metadata) != action["metadata"]:
            raise PublisherError(f"{metadata.module}: metadata changed after planning")
        validate_sources(metadata, entries)
        entry = entries.get(metadata.package_name)
        check_version(metadata, entry)
        current = (entry["code"], entry["version"]) if entry else (0, None)
        if current != (action["targetCode"], action["targetVersion"]):
            raise PublisherError(f"{metadata.module}: target index changed after planning; rerun the workflow")
        built_apk = built_apks / metadata.apk_name
        verify_apk_file(built_apk)
        pending.append((action, metadata, built_apk, publication_icon(source_root, metadata)))

    release_manifest: list[dict[str, Any]] = []
    notes_dir.mkdir(parents=True, exist_ok=True)
    for action, metadata, built_apk, icon in pending:
        entry = entries.get(metadata.package_name)
        if entry is None:
            entry = {
                "name": f"Tachiyomi: {metadata.extension_name}",
                "pkg": metadata.package_name,
                "lang": metadata.lang,
                "nsfw": int(metadata.nsfw),
                "sources": metadata.sources,
            }
            index.append(entry)
            entries[metadata.package_name] = entry

        apk_dir = (target_root / "apk").resolve()
        apk_dir.mkdir(exist_ok=True)
        destination = (apk_dir / metadata.apk_name).resolve()
        if destination.parent != apk_dir:
            raise PublisherError(f"Unsafe APK destination: {destination}")
        for old_apk in apk_dir.glob(f"tachiyomi-{metadata.lang}.{metadata.module}-v*.apk"):
            if old_apk.resolve() != destination:
                old_apk.unlink()
        shutil.copy2(built_apk, destination)
        (target_root / "icon").mkdir(exist_ok=True)
        shutil.copyfile(icon, target_root / "icon" / f"{metadata.package_name}.png")

        entry["apk"] = metadata.apk_name
        entry["code"] = metadata.version_code
        entry["version"] = metadata.version
        if metadata.lang == "all":
            entry["sources"] = metadata.sources
        else:
            # Preserve legacy display names in the publication repository.
            entry["sources"][0]["baseUrl"] = metadata.sources[0]["baseUrl"]

        target_apk = target_root / "apk" / metadata.apk_name
        verify_apk_file(target_apk)
        notes = f"## {action['releaseName']}\n\n{action['changelog'].strip()}\n"
        notes_path = notes_dir / f"{metadata.lang}.{metadata.module}.md"
        notes_path.write_text(notes, encoding="utf-8", newline="\n")
        release_manifest.append(
            {
                "module": metadata.module,
                "tag": action["tag"],
                "releaseName": action["releaseName"],
                "apk": str(target_apk),
                "apkName": metadata.apk_name,
                "notes": str(notes_path),
            },
        )

    write_json(target_root / "index.json", index)
    write_json(target_root / "index.min.json", index)
    write_json(release_manifest_path, release_manifest)


def verify_staged(source_root: Path, target_root: Path, plan_path: Path) -> None:
    plan = load_json(plan_path)
    normal = load_json(target_root / "index.json")
    compact = load_json(target_root / "index.min.json")
    if normal != compact:
        raise PublisherError("index.json and index.min.json are not semantically identical")
    entries = {entry.get("pkg"): entry for entry in compact}

    for action in plan["actions"]:
        metadata = parse_module_metadata(source_root, action["module"], action["metadata"]["lang"])
        if asdict(metadata) != action["metadata"]:
            raise PublisherError(f"{metadata.module}: metadata changed after planning")
        validate_sources(metadata, entries)
        entry = entries.get(metadata.package_name)
        if entry is None:
            raise PublisherError(f"{metadata.module}: package missing after staging")
        icon = target_root / "icon" / f"{metadata.package_name}.png"
        if not icon.is_file() or sha256(icon) != sha256(publication_icon(source_root, metadata)):
            raise PublisherError(f"{metadata.module}: subscription icon mismatch")
        expected = (metadata.apk_name, metadata.version_code, metadata.version)
        actual = (entry.get("apk"), entry.get("code"), entry.get("version"))
        if actual != expected:
            raise PublisherError(f"{metadata.module}: staged index mismatch: {actual} != {expected}")
        if metadata.lang == "all" and entry["sources"] != metadata.sources:
            raise PublisherError(f"{metadata.module}: staged multilingual sources mismatch")
        if entry["sources"][0].get("baseUrl") != metadata.sources[0]["baseUrl"]:
            raise PublisherError(f"{metadata.module}: staged source base URL mismatch")
        verify_apk_file(target_root / "apk" / metadata.apk_name)


def write_github_outputs(path: Path, plan: dict[str, Any]) -> None:
    matrix = json.dumps(plan["buildMatrix"], separators=(",", ":"))
    with path.open("a", encoding="utf-8", newline="\n") as output:
        output.write(f"build_matrix={matrix}\n")


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as file:
        for chunk in iter(lambda: file.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser()
    commands = parser.add_subparsers(dest="command", required=True)

    plan = commands.add_parser("plan")
    plan.add_argument("--source-root", type=Path, required=True)
    plan.add_argument("--target-root", type=Path, required=True)
    plan.add_argument("--module", required=True)
    plan.add_argument("--releases", type=Path)
    plan.add_argument("--output", type=Path, required=True)
    plan.add_argument("--github-output", type=Path)

    stage = commands.add_parser("stage")
    stage.add_argument("--source-root", type=Path, required=True)
    stage.add_argument("--target-root", type=Path, required=True)
    stage.add_argument("--built-apks", type=Path, required=True)
    stage.add_argument("--plan", type=Path, required=True)
    stage.add_argument("--release-manifest", type=Path, required=True)
    stage.add_argument("--notes-dir", type=Path, required=True)

    verify = commands.add_parser("verify")
    verify.add_argument("--source-root", type=Path, required=True)
    verify.add_argument("--target-root", type=Path, required=True)
    verify.add_argument("--plan", type=Path, required=True)

    checksum = commands.add_parser("sha256")
    checksum.add_argument("path", type=Path)
    return parser


def main() -> int:
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    if hasattr(sys.stderr, "reconfigure"):
        sys.stderr.reconfigure(encoding="utf-8")
    args = build_parser().parse_args()
    try:
        if args.command == "plan":
            plan = make_plan(args.source_root, args.target_root, args.module, args.releases)
            write_json(args.output, plan)
            if args.github_output:
                write_github_outputs(args.github_output, plan)
            print(json.dumps(plan, ensure_ascii=False, indent=2))
        elif args.command == "stage":
            stage_release(
                args.source_root,
                args.target_root,
                args.built_apks,
                args.plan,
                args.release_manifest,
                args.notes_dir,
            )
        elif args.command == "verify":
            verify_staged(args.source_root, args.target_root, args.plan)
        elif args.command == "sha256":
            print(sha256(args.path))
    except PublisherError as exc:
        print(f"publisher error: {exc}", file=sys.stderr)
        if summary := os.getenv("GITHUB_STEP_SUMMARY"):
            with Path(summary).open("a", encoding="utf-8") as output:
                output.write(f"## 發布已停止\n\n```text\n{exc}\n```\n")
            for message in str(exc).splitlines():
                print("::error title=發布檢查未通過::" + message.replace("%", "%25"))
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
