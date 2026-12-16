"""Calculate the default Mihon/Tachiyomi HttpSource ID, not an APK/package ID.

Inputs are runtime name, lang and HttpSource.versionId (default 1), not the
romanized Gradle extName or APK extVersionCode. Published override IDs remain
authoritative, including IDs created by this script's old MurmurHash algorithm.

Reference verified 2026-12-17 (also documented by extensions-lib v1.4.2.1):
https://github.com/mihonapp/mihon/blob/e432937015fd6a8ba91f9cfec4e1692e6a265c3c/source-api/src/main/kotlin/eu/kanade/tachiyomi/source/online/HttpSource.kt#L94-L98
"""

import argparse
import hashlib
import json
import re
import sys
from urllib.parse import urlsplit


def generate_id(name: str, lang: str, version_id: int = 1) -> int:
    """Hash exact runtime values: lowercase only name, without trimming."""
    if not name.strip() or not lang.strip():
        raise ValueError("Source name and language must not be blank.")
    if type(version_id) is not int or not -(2**31) <= version_id < 2**31:
        raise ValueError("versionId must be a Kotlin Int (-2147483648..2147483647).")
    key = f"{name.lower()}/{lang}/{version_id}"
    digest = hashlib.md5(key.encode("utf-8"), usedforsecurity=False).digest()
    return int.from_bytes(digest[:8], "big") & 0x7FFFFFFFFFFFFFFF


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        description="Calculate the default HttpSource ID from runtime name and language.",
        epilog="Published sources with override val id must keep their existing ID.",
    )
    parser.add_argument("--name", help="Exact Source.name, not package or romanized extName")
    parser.add_argument("--lang", action="append", help="Exact Source.lang. Repeat for a factory, e.g. --lang zh --lang en.")
    parser.add_argument("--base-url", help="Emit sources.json for multiple languages, optionally using {lang} in the URL")
    parser.add_argument("--published-id", type=int, help="Compare a single published override ID without changing it")
    parser.add_argument(
        "--version-id", type=int, default=1,
        help="HttpSource.versionId (default: 1), NOT extVersionCode",
    )
    argv = sys.argv[1:] if argv is None else argv
    args = parser.parse_args(argv)
    if not argv:
        try:
            args.name = input("Runtime source name (not package):\n> ")
            args.lang = [input("Source language (e.g. zh):\n> ")]
            args.version_id = int(input("HttpSource.versionId [1] (not extVersionCode):\n> ") or "1")
        except (EOFError, ValueError) as error:
            parser.error(f"Invalid input: {error}")
    elif args.name is None or args.lang is None:
        parser.error("--name and --lang are required together; omit all arguments for interactive input.")

    if args.published_id is not None and (len(args.lang) != 1 or not 0 < args.published_id < 2**63):
        parser.error("--published-id requires one language and a positive Kotlin Long")
    if args.base_url is not None:
        if len(args.lang) < 2 or not all(re.fullmatch(r"[a-z]{2}(-[A-Za-z0-9]+)*", lang) for lang in args.lang):
            parser.error("--base-url requires at least two concrete language codes")
        try:
            site = urlsplit(args.base_url.replace("{lang}", args.lang[0]))
            if site.scheme not in {"https", "http"} or not site.hostname or site.username is not None:
                parser.error("Use a public HTTP(S) base URL without credentials")
        except ValueError as exc:
            parser.error(str(exc))
    try:
        ids = [generate_id(args.name, lang, args.version_id) for lang in args.lang]
    except ValueError as exc:
        parser.error(str(exc))
    if len(set(ids)) != len(ids) or 0 in ids:
        parser.error("Source IDs must be unique and positive")
    if args.base_url:
        print(json.dumps([
            {"id": str(number), "lang": lang, "name": args.name, "baseUrl": args.base_url.replace("{lang}", lang)}
            for lang, number in zip(args.lang, ids)
        ], ensure_ascii=False, indent=2))
        return 0
    for lang, default_id in zip(args.lang, ids):
        source_id = args.published_id or default_id
        print(f"Hash input: {args.name.lower()}/{lang}/{args.version_id}")
        print(f"Default ID: {default_id}")
        print(f"Source ID: {source_id}")
        if len(ids) == 1:
            print(f"Gradle: extId = {source_id}")
        print(f"Kotlin: override val id: Long = {source_id}L")
    print("Keep an existing published override ID; the default is for new sources.")
    return 0


if __name__ == "__main__":
    # Windows redirected pipes otherwise inherit a legacy locale such as cp950.
    sys.stdin.reconfigure(encoding="utf-8")
    sys.stdout.reconfigure(encoding="utf-8")
    sys.stderr.reconfigure(encoding="utf-8")
    raise SystemExit(main())
