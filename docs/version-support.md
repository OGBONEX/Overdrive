# Minecraft version support

## Launcher

The launcher reads Mojang's official version_manifest_v2.json at runtime. Instance creation and the Modrinth game-version filter show official Minecraft Java releases from 1.20 onward, including the newest release present in Mojang's manifest. Older versions and snapshots are not offered by the normal instance selector. The launcher validates the selected version before creating an instance.

Fabric installation checks Fabric Meta for a published loader for the selected Minecraft version before running the official Fabric installer. Fabric installation is only available where Fabric publishes a compatible loader.

This is version discovery, instance configuration, and Fabric profile installation. It does not mean every version has been launched or smoke-tested. Native game launch still requires an authenticated Minecraft session.

## OverDrive Fabric client

Version-specific client build targets currently include:

| Minecraft | Java | Mappings | Fabric API | Build target |
|---|---:|---|---|---|
| 1.20.1 | 17 | Yarn 1.20.1+build.10 | 0.92.13+1.20.1 | client |
| 1.20.4 | 17 | Yarn 1.20.4+build.3 | 0.97.3+1.20.4 | client-1.20.4 |

The 1.20.4 target reuses the shared client source while compiling against its own Minecraft, mappings, Loader, and Fabric API dependencies. Each output JAR declares its exact Minecraft dependency. It must not be installed into another game version.

These are build targets, not a claim that every version is fully supported in live gameplay. A target is promoted to supported only after its build passes and it receives a launch smoke test. The current source is not yet ported to Minecraft 1.20.5 through 1.21.11 or 26.1 and newer.

Minecraft 26.1 introduced unobfuscated game code and requires Mojang mappings plus the non-remapping Loom plugin; older client JARs cannot simply be reused. The 26.1+ port therefore needs a separate source/build target and manual API and Mixin migration. Fabric documents the plugin split and mapping migration requirements in its official guides.

Long-term target: Minecraft Java 1.20 through the latest release, with separate version-specific builds and tested compatibility.
