#!/usr/bin/env python3
"""Sign planned Android packages or check the existing subscription offline."""

from __future__ import annotations

import argparse
import base64
import hashlib
import json
import os
import re
import subprocess
import tempfile
from pathlib import Path


def require(condition: bool, message: str) -> None:
    if not condition:
        raise ValueError(message)


def run(*cmd: object, password: str | None = None) -> bytes:
    env = os.environ.copy()
    if password is not None:
        env["SIGNING_PASSWORD"] = password
    return subprocess.run([str(arg) for arg in cmd], env=env, check=True, stdout=subprocess.PIPE).stdout


def android_tools() -> Path:
    sdk = Path(os.environ["ANDROID_HOME"]) / "build-tools"
    installed = [p for p in sdk.iterdir() if re.fullmatch(r"\d+\.\d+\.\d+", p.name)]
    require(bool(installed), "No stable Android SDK Build Tools found")
    return max(installed, key=lambda p: tuple(map(int, p.name.split("."))))


def check_identity(tools: Path, apk: Path, package: str, version: str, code: int) -> None:
    require(apk.is_file() and not apk.is_symlink(), f"Missing or unsafe APK: {apk.name}")
    aapt = tools / ("aapt.exe" if os.name == "nt" else "aapt")
    line = run(aapt, "dump", "badging", apk).decode("utf-8").splitlines()[0]
    fields = dict(re.findall(r"(\w+)='([^']*)'", line))
    require(
        (fields.get("name"), fields.get("versionName"), fields.get("versionCode")) == (package, version, str(code)),
        f"Unexpected application ID or version: {apk.name}",
    )


def verify_certificate(tools: Path, apk: Path, fingerprint: str) -> None:
    # Build Tools 37 changed signer labels. Hash the verified certificate itself.
    result = run("java", "-jar", tools / "lib/apksigner.jar", "verify", "--print-certs-pem", apk)
    blocks = re.findall(rb"-----BEGIN CERTIFICATE-----(.*?)-----END CERTIFICATE-----", result, re.S)
    require(len(blocks) == 1, f"Expected one signing certificate for {apk.name}, found {len(blocks)}")
    certificate = base64.b64decode(b"".join(blocks[0].split()), validate=True)
    require(hashlib.sha256(certificate).hexdigest() == fingerprint, f"Signing certificate mismatch: {apk.name}")
    print(f"Verified {apk.name}")


def verify_index(root: Path, fingerprint: str) -> None:
    def read(name: str):
        return json.loads((root / name).read_text(encoding="utf-8"))

    require(read("repo.json")["meta"]["signingKeyFingerprint"] == fingerprint, "repo.json signer mismatch")
    index = read("index.min.json")
    require(index and index == read("index.json"), "Subscription indexes differ or are empty")
    tools = android_tools()
    for entry in index:
        name = entry["apk"]
        require(Path(name).name == name and name.endswith(".apk"), "Invalid APK name in subscription")
        apk = root / "apk" / name
        check_identity(tools, apk, entry["pkg"], entry["version"], entry["code"])
        verify_certificate(tools, apk, fingerprint)


def sign(fingerprint: str, matrix: list[dict[str, str]], workspace: Path) -> None:
    encoded = os.environ.pop("EXTENSION_KEYSTORE_BASE64")
    password = os.environ.pop("EXTENSION_KEYSTORE_PASSWORD")
    require(bool(encoded and password), "Missing signing environment secrets")
    with tempfile.TemporaryDirectory(dir=workspace) as private:
        key = Path(private) / "extension.p12"
        key.write_bytes(base64.b64decode(encoded, validate=True))
        args = ["-keystore", key, "-storetype", "PKCS12", "-alias", "extension", "-storepass:env", "SIGNING_PASSWORD"]
        certificate = run("keytool", "-exportcert", *args, password=password)
        require(hashlib.sha256(certificate).hexdigest() == fingerprint, "Wrong signing key")
        # Prove private-key access even when the operator only requests a signing check.
        run("keytool", "-certreq", *args, "-keypass:env", "SIGNING_PASSWORD", password=password)
        print(f"Verified signing key SHA-256 {fingerprint}")
        if not matrix:
            return

        tools = android_tools()
        output = workspace / "signed"
        output.mkdir()
        for item in matrix:
            name, lang, module = item["apk"], item["lang"], item["module"]
            require(bool(re.fullmatch(r"(?:[a-z]{2}|all)", lang) and re.fullmatch(r"[a-z0-9]+", module)), "Invalid module")
            match = re.fullmatch(rf"tachiyomi-{lang}\.{module}-v(1\.6\.([1-9]\d*))\.apk", name)
            if not match:
                raise ValueError("APK does not match the planned module")
            unsigned = workspace / "unsigned" / name
            signed = output / name
            check_identity(tools, unsigned, f"eu.kanade.tachiyomi.extension.{lang}.{module}", match[1], int(match[2]))
            run(
                "java", "-jar", tools / "lib/apksigner.jar", "sign", "--ks", key,
                "--ks-key-alias", "extension", "--ks-pass", "env:SIGNING_PASSWORD",
                "--key-pass", "env:SIGNING_PASSWORD", "--v4-signing-enabled", "false",
                "--out", signed, unsigned, password=password,
            )
            verify_certificate(tools, signed, fingerprint)


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--fingerprint", required=True)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--verify-index", type=Path)
    mode.add_argument("--check-key", action="store_true")
    mode.add_argument("--sign", metavar="BUILD_MATRIX")
    args = parser.parse_args()
    require(bool(re.fullmatch(r"[0-9a-f]{64}", args.fingerprint)), "Invalid signing fingerprint")
    if args.verify_index is not None:
        verify_index(args.verify_index, args.fingerprint)
    else:
        packages = [] if args.check_key else json.loads(args.sign)["include"]
        require(args.check_key or bool(packages), "Empty signing plan")
        sign(args.fingerprint, packages, Path(os.environ["RUNNER_TEMP"]))


if __name__ == "__main__":
    main()
