#!/usr/bin/env python3
"""Check a built mod archive for loader metadata and missing Fabric entrypoint classes.
This is a structural check, not a substitute for launching Minecraft.
"""
import argparse
import json
import pathlib
import zipfile

def check(path, loader):
    with zipfile.ZipFile(path) as jar:
        names = set(jar.namelist())
        if loader in ("fabric", "quilt"):
            if "fabric.mod.json" not in names:
                raise ValueError("missing fabric.mod.json")
            meta = json.loads(jar.read("fabric.mod.json"))
            if meta.get("id") != "overdrive":
                raise ValueError("unexpected mod id")
            if "${version}" in meta.get("version", ""):
                raise ValueError("unexpanded version")
            for entries in meta.get("entrypoints", {}).values():
                for entry in entries:
                    if isinstance(entry, dict):
                        entry = entry.get("value", "")
                    if not isinstance(entry, str):
                        continue
                    cls = entry.split("::", 1)[0].replace(".", "/") + ".class"
                    if cls not in names:
                        raise ValueError("missing entrypoint class: " + cls)
            for config in meta.get("mixins", []):
                if isinstance(config, dict):
                    config = config.get("config")
                if config not in names:
                    raise ValueError("missing mixin config: " + str(config))
                mixins = json.loads(jar.read(config))
                package = mixins.get("package", "").replace(".", "/")
                for group in ("mixins", "client", "server"):
                    for cls in mixins.get(group, []):
                        name = (package + "/" if package else "") + cls.replace(".", "/") + ".class"
                        if name not in names:
                            raise ValueError("missing mixin class: " + name)
        elif loader == "forge":
            if "META-INF/mods.toml" not in names:
                raise ValueError("missing Forge metadata")
        elif loader == "neoforge":
            if "META-INF/neoforge.mods.toml" not in names:
                raise ValueError("missing NeoForge metadata")
        else:
            raise ValueError("unknown loader")
    print("Archive structure OK:", path)

if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("loader", choices=("fabric", "forge", "neoforge", "quilt"))
    parser.add_argument("jar", type=pathlib.Path)
    args = parser.parse_args()
    check(args.jar, args.loader)
