#!/usr/bin/env python3
"""Report source-project coverage for official Minecraft releases, not build success."""
import argparse
import json
import pathlib
import re
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parents[1]
VERSION = re.compile(r"^(\d+)\.(\d+)(?:\.(\d+))?$")
MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"

def version_key(value):
    match = VERSION.fullmatch(value)
    if not match:
        return None
    return tuple(int(x or 0) for x in match.groups())

def inventory():
    result = {loader: set() for loader in ("fabric", "forge", "neoforge", "quilt")}
    if (ROOT / "client/build.gradle").is_file():
        result["fabric"].add("1.20.1")
    for folder in ROOT.glob("client-*"):
        version = folder.name.removeprefix("client-")
        if version_key(version) and (folder / "build.gradle").is_file():
            result["fabric"].add(version)
    for loader in ("forge", "neoforge", "quilt"):
        base = ROOT / "loaders" / loader
        if base.exists():
            for folder in base.iterdir():
                if version_key(folder.name) and (folder / "build.gradle").is_file():
                    result[loader].add(folder.name)
    return result

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--manifest", help="Local Mojang version manifest JSON")
    args = parser.parse_args()
    if args.manifest:
        data = json.loads(pathlib.Path(args.manifest).read_text())
    else:
        with urllib.request.urlopen(MANIFEST, timeout=30) as response:
            data = json.load(response)
    versions = sorted({v["id"] for v in data["versions"]
                       if v["type"] == "release" and version_key(v["id"])
                       and (1, 18, 0) <= version_key(v["id"]) <= (26, 4, 999)},
                      key=version_key)
    projects = inventory()
    print("# OverDrive source coverage\n")
    print("Project means a Gradle build file exists; it does not mean the port builds or has feature parity.\n")
    print("| Minecraft | Fabric | Forge | NeoForge | Quilt |")
    print("|---|---|---|---|---|")
    for version in versions:
        cells = ["project" if version in projects[loader] else "missing"
                 for loader in projects]
        print("| " + " | ".join([version] + cells) + " |")
    print("\n## Project counts\n")
    for loader, present in projects.items():
        print(f"- {loader}: {len(present.intersection(versions))}/{len(versions)} official releases")
    unknown = sorted(set.union(*projects.values()) - set(versions), key=version_key)
    if unknown:
        print("\nProjects outside the official release range or absent from manifest: " + ", ".join(unknown))

if __name__ == "__main__":
    main()
