# Minecraft version support

## Launcher

The launcher reads Mojang's official `version_manifest_v2.json` at runtime. Instance creation and the Modrinth game-version filter show official Minecraft Java releases from 1.20 onward, including the newest release present in Mojang's manifest. Older versions and snapshots are not offered by the normal instance selector. The launcher validates the selected version before creating an instance.

Fabric installation checks Fabric Meta for a published loader for the selected Minecraft version before running the official Fabric installer. Fabric installation is only available where Fabric publishes a compatible loader.

This is version discovery, instance configuration, and Fabric profile installation. It does not mean every version has been launched or smoke-tested. Native game launch still requires an authenticated Minecraft session.

## OverDrive Fabric client

The current client build targets Minecraft Java 1.20.1, Java 17, Fabric Loader, and Fabric API. A single Fabric client JAR is not compatible with every Minecraft release because Minecraft's client APIs, mappings, and Java requirements change between versions.

Additional client ports must be separate version-specific builds and are only considered supported after a successful build and launch smoke test on that version. The long-term product target remains Minecraft Java 1.20 through the latest release. The launcher must only offer an OverDrive client JAR for a Minecraft version after that port has been built and tested.
