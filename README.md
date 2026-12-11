# OverDrive

**OverDrive** is a Minecraft: Java Edition client and standalone launcher.

## Products

- **OVERDRIVE Client** — a Fabric client with a custom title screen. It has no in-game module menu and no Right Shift GUI binding.
- **OVERDRIVE Launcher** — a separate desktop app inspired by Modrinth's clean content-discovery and instance-management experience.

## Launcher

The launcher is built independently from the Fabric client:

```bash
gradle :launcher:run
```

It currently includes Modrinth catalogue search and local instance creation. Microsoft authentication, content installation, Fabric setup, and game launching remain planned work and are not yet advertised as complete.

## Client

Initial build target: Minecraft 1.20.1, Java 17, Fabric.

```bash
gradle :client:build
```

A version is supported only after its artifact builds and passes an in-game smoke test.
