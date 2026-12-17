"""Prepare the Pages build from the repo branch, never from unpublished source versions."""

import argparse
import re
import subprocess
import tempfile
import zipfile
from pathlib import Path

from publish_extensions import PublisherError, flatten_releases, sha256, target_entries, write_json

OUTPUT = Path(__file__).resolve().parents[2] / "page" / "generated"
REPOSITORY = "LittleSurvival/copymanga-copy20"


def website_catalog(target_root: Path, releases_path: Path) -> list[dict]:
    index, _ = target_entries(target_root)
    if not index:
        raise PublisherError("Empty subscription")

    assets = {}
    for tag, release in flatten_releases(releases_path).items():
        if release.get("draft") or release.get("prerelease") or not release.get("published_at"):
            continue
        for asset in release.get("assets", []):
            assets.setdefault(asset["name"], []).append((tag, release, asset.get("digest")))

    catalog = []
    for entry in index:
        apk = entry["apk"]
        package = entry["pkg"].removeprefix("eu.kanade.tachiyomi.extension.")
        matches = assets.get(apk, [])
        if (not re.fullmatch(r"(?:[a-z]{2}|all)\.[a-z0-9]+", package)
                or not re.fullmatch(r"\d+\.\d+\.\d+", entry["version"])
                or apk != f"tachiyomi-{package}-v{entry['version']}.apk" or len(matches) != 1):
            raise PublisherError(f"{apk}: expected exactly one matching public release asset")
        tag, release, digest = matches[0]
        checksum = sha256(target_root / "apk" / apk)
        if digest != f"sha256:{checksum}":
            raise PublisherError(f"{apk}: release SHA-256 differs from the subscription")

        body = (release.get("body") or "").replace("\r\n", "\n")
        notes = re.search(r"(?ms)^> Info[ \t]*\n(.+?)^> Update[ \t]*\n(.+)$", body)
        if not notes or not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9._-]*", tag):
            raise PublisherError(f"{apk}: unexpected release notes or tag")
        alias = entry["name"].removeprefix("Tachiyomi: ")
        catalog.append({
            "name": entry["sources"][0]["name"] if entry["lang"] != "all" else alias,
            "alias": alias,
            "pkg": entry["pkg"],
            "nsfw": bool(entry["nsfw"]),
            "version": entry["version"],
            "apk": apk,
            "tag": tag,
            "published": release["published_at"],
            "sha256": checksum,
            "info": notes[1].strip(),
            "updates": notes[2].strip(),
        })
    return catalog


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--target-root", type=Path, help="Checked out repo branch (default: git archive origin/repo)")
    args = parser.parse_args()

    with tempfile.TemporaryDirectory() as temp:
        root = args.target_root
        if root is None:
            # Local development does not need a second working tree.
            root = Path(temp) / "publication"
            archive = Path(temp) / "publication.zip"
            subprocess.run(["git", "archive", "-o", archive, "origin/repo"], cwd=OUTPUT.parents[1], check=True)
            with zipfile.ZipFile(archive) as files:
                files.extractall(root)
        releases = Path(temp) / "releases.json"
        with releases.open("wb") as stream:
            subprocess.run(["gh", "api", "--paginate", "--slurp", f"repos/{REPOSITORY}/releases?per_page=100"],
                           stdout=stream, check=True)
        catalog = website_catalog(root, releases)
        OUTPUT.mkdir(exist_ok=True)
        for item in catalog:
            name = item["pkg"] + ".png"
            (OUTPUT / name).write_bytes((root / "icon" / name).read_bytes())
        write_json(OUTPUT / "catalog.json", catalog)
        print(f"Prepared {len(catalog)} published extensions")


if __name__ == "__main__":
    main()
