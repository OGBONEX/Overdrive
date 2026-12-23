#!/usr/bin/env python3
"""Build the public AstraX update manifest from a completed GitHub Release."""
import argparse
import json
import re
from pathlib import Path

PLATFORMS = (
    "windows-x64",
    "windows-arm64",
    "macos-intel-x64",
    "macos-arm64",
    "linux-x64",
    "linux-arm64",
)
RELEASE_PREFIX = "https://github.com/OGBONEX/Overdrive/releases/download/"


def read_checksums(path: Path) -> dict[str, str]:
    result = {}
    for line in path.read_text(encoding="utf-8").splitlines():
        parts = line.strip().split()
        if len(parts) >= 2 and re.fullmatch(r"[a-fA-F0-9]{64}", parts[0]):
            result[parts[-1].lstrip("*")] = parts[0].lower()
    return result


def build(release: dict, checksums: dict[str, str]) -> dict:
    tag = str(release.get("tag_name", ""))
    match = re.fullmatch(r"v([0-9A-Za-z.+_-]{1,64})", tag)
    if not match:
        raise ValueError(f"Unsupported AstraX release tag: {tag!r}")
    version = match.group(1)
    assets = {
        str(asset.get("name", "")): str(asset.get("browser_download_url", ""))
        for asset in release.get("assets", [])
    }
    downloads = {}
    for platform in PLATFORMS:
        filename = f"AstraX-{version}-{platform}-update.zip"
        url = assets.get(filename, "")
        digest = checksums.get(filename, "")
        if url.startswith(RELEASE_PREFIX) and re.fullmatch(r"[a-f0-9]{64}", digest):
            downloads[platform] = {"downloadUrl": url, "sha256": digest}
    if not downloads:
        raise ValueError("Release has no platform update ZIP with a matching SHA-256 checksum.")
    return {
        "version": version,
        "notes": str(release.get("body") or "A new AstraX launcher version is available.")[:4000],
        "downloads": downloads,
    }


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--release", required=True, type=Path)
    parser.add_argument("--checksums", required=True, type=Path)
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()
    release = json.loads(args.release.read_text(encoding="utf-8"))
    manifest = build(release, read_checksums(args.checksums))
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(manifest, indent=2) + "\\n", encoding="utf-8")


if __name__ == "__main__":
    main()
