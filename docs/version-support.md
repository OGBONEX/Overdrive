# Minecraft version support

The product target is Minecraft Java Edition 1.20 through the latest release.

## Compatibility strategy

Minecraft's client APIs and Java requirements change between release lines. OVERDRIVE will therefore ship version-specific client builds that share the same product design and module contracts, rather than pretending one compiled JAR can safely run across every release.

The first implementation milestone establishes the client architecture against Minecraft 1.20.1. Subsequent version targets will be added and tested as separate compatibility builds. The current Fabric toolchain also distinguishes the Loom plugin used for obfuscated releases (through 1.21.11) from the plugin used for non-obfuscated releases (26.1 and newer); that boundary is handled in the build configuration for each target.

A version is considered supported only after its build succeeds and the client has been launched and smoke-tested on that version.
