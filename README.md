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


## Optional Paper identity bridge

The repository includes an optional `paper-plugin/` companion for servers that want server-scoped OverDrive account identity. Build it with `gradle :paper-plugin:build`, install the JAR in the Paper server's `plugins` folder, and configure its backend URL. Players sign in from the Fabric client's **OverDrive Account** screen. The server validates short-lived, single-use tickets; account passwords and long-lived account tokens are not sent to the game server. See [paper-plugin/README.md](paper-plugin/README.md).

## Launcher updates

The launcher checks the configured OverDrive service's `/v1/launcher/latest` endpoint. Configure `OVERDRIVE_LAUNCHER_VERSION`, `OVERDRIVE_LAUNCHER_URL`, `OVERDRIVE_LAUNCHER_SHA256`, and optionally `OVERDRIVE_LAUNCHER_NOTES` on the backend. Publish the Gradle launcher distribution ZIP over HTTPS and set the exact SHA-256 digest. The launcher verifies the download before staging a restart update. Automatic updating requires the packaged distribution and a deployed update feed; it does not work when running from an IDE.


## Discord Rich Presence

The Fabric client can optionally publish a small Discord activity. Create an application in the Discord Developer Portal, copy its **Application ID**, then set the environment variable `OVERDRIVE_DISCORD_APP_ID` before starting Minecraft. You can also pass `-Doverdrive.discord.appId=YOUR_APPLICATION_ID` to the Java process. If the ID is absent or invalid, Discord RPC stays disabled.

Presence uses Discord's local IPC connection; it does not send server addresses, world names, coordinates, chat, or account credentials. Discord must be running on the same computer. The feature retries when Discord is unavailable and does not block game ticks.
