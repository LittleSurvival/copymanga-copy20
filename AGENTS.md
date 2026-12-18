# CopyManga Copy20

## Before editing

- Read [tachiyomi-extension](skills/tachiyomi-extension/SKILL.md) for source work. Follow its [file tree](skills/tachiyomi-extension/references/file-tree.md) and choose the closest HTML or REST example in [example/](example/).
- Check the working tree. Preserve unrelated edits, existing function order and the pinned [dependencies](gradle/libs.versions.toml). Use UTF-8, LF and the repository's [.editorconfig](.editorconfig).
- When working as the repository owner (`LittleSurvival`), commit and push authorized changes directly to `main` without creating a branch or PR. If an owner-authored PR already exists for the task, merge it directly using owner privileges. Keep local verification and explicit release approval in place.

## Source changes

- Work in `src/<lang>/<module>/`. Use `extId` for a single source. For multiple languages, use `src/all/` with a factory and matching `sources.json` entries.
- Preserve published package names, source IDs, language codes, URL identifiers and preference keys. Use [exId_calculator.py](.github/scripts/exId_calculator.py) for new IDs. A port may keep the upstream ID for the same source and language. [UPSTREAM.md](skills/tachiyomi-extension/references/modules.md#沿用其他書庫的-id) is optional. Preserve applicable licenses and notices.
- Check requests and responses against the site. Keep authentication data out of code, logs and examples. Respect access controls and rate limits.
- Keep site-specific logic in its module. For changes to `lib/` or `core/`, follow the [shared library review](skills/tachiyomi-extension/references/libraries.md) and identify affected sources.

## Verification and review

- With JDK 17 and the Android SDK, set `CI=true` to prevent automatic formatting. Run `lintKotlin`, `assembleDebug` and applicable existing tests for each affected module. Gradle loads all four examples by default. They only build Debug APKs.
- Follow the [testing guide](skills/tachiyomi-extension/references/testing.md) as the environment permits. Report what you verified in the build, reader and live site, including any gaps. Contributors do not submit tests or fixtures.
- PRs may change any combination of `core/`, `lib/` and `src/`. [The path check on main](.github/workflows/pr-scope.yml) checks both sides of renames and rejects other paths, including root files. Keep root and module `tests/` directories local.
- Before [PR checks](.github/workflows/pr-check.yml), stage new files and run `python .github/scripts/check_structure.py --base origin/main` against an up-to-date base. Check the diff for unrelated changes and secrets.

## Releases

- `main` holds source code and the website. `repo` holds signed APKs, icons and subscription metadata. Never force-sync these branches.
- Keep `changelog.md` beside each source's `build.gradle`. New modules start at `extVersionCode = 1`. With explicit release approval, set an existing module to its published `code` in `repo/index.min.json` plus one.
- The [manual workflow](.github/workflows/publish-extensions.yml) discovers `src/` modules. Select `all` or one module. It never edits versions and stops the entire selection on any version error. Keep signing credentials in the protected `extension-signing` environment.
