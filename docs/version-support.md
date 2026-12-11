# Minecraft version support

## Launcher

The launcher reads Mojang's official `version_manifest_v2.json` at runtime. The instance creation selector includes every version in the manifest, including release and snapshot entries, instead of a hard-coded version list. Each instance records its selected Minecraft version, and the Fabric installer uses that instance's version.

This is version discovery and instance configuration across the official Java version catalog. It does not mean every historical version has been installed or smoke-tested. Fabric Loader itself only supports the Minecraft versions published by Fabric; installation can fail for versions outside that compatibility range. Native game launch is still gated on a valid authenticated Minecraft session.

## OverDrive Fabric client

The current client build targets Minecraft Java 1.20.1, Java 17, Fabric Loader, and Fabric API. A single Fabric client JAR is not compatible with every Minecraft release because Minecraft's client APIs and Java requirements change between versions.

Additional client ports must be separate version-specific builds and are only considered supported after a successful build and launch smoke test on that version. The long-term product target remains Minecraft Java 1.20 through the latest release.
