# OVERDRIVE

**OVERDRIVE** is a Minecraft: Java Edition client and launcher project.

The client and launcher live in this repository as separate products with independent build configurations.

## Products

- **OVERDRIVE Client** — a Fabric client focused on a polished, restrained interface and useful client-side features.
- **OVERDRIVE Launcher** — a separate desktop application for managing Minecraft Java installations, Fabric profiles, mods, and resource packs. Launcher implementation follows the client foundation.

## Client development

- Initial build target: Minecraft **1.20.1**.
- Product compatibility goal: Minecraft **1.20 through the latest release**.
- Mod loader: Fabric.
- Language: Java.
- Default ClickGUI key: **Right Shift**.
- Visual direction: premium desktop software, with restrained electric-blue accents.

The full version range will be delivered as tested, version-specific builds. A Minecraft version is not advertised as supported until its artifact builds and passes an in-game smoke test.

## Build

Install a JDK and Gradle, then run:

```bash
gradle :client:build
```

The remapped mod JAR is produced in `client/build/libs/`.

## Repository layout

```text
client/       Fabric client
launcher/     Launcher project notes and, later, launcher source
shared/       Shared contracts when required
 docs/        Architecture and compatibility notes
.github/      Continuous integration
```

See [the architecture notes](docs/architecture.md) and [version support policy](docs/version-support.md).
