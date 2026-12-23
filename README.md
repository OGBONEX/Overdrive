# AstraX

**AstraX** is a Minecraft: Java Edition client and standalone launcher.

## Products

- **AstraX Client** — a Fabric client with a custom title screen. It has no in-game module menu and no Right Shift GUI binding.
- **AstraX Launcher** — a separate desktop app inspired by Modrinth's clean content-discovery and instance-management experience.

## Launcher

The launcher is built independently from the Fabric client:

```bash
gradle :launcher:run
```

The launcher includes Modrinth discovery and version selection, per-instance content installs, Vanilla/Fabric instance creation, modpack imports for Vanilla/Fabric/Forge/NeoForge/Quilt, instance import/export/duplication, install-only game preparation, managed Java runtimes, Microsoft device-code sign-in, native game launching, settings and Discord Rich Presence. These workflows still require end-to-end smoke tests against real accounts and modpacks before being called production-ready.

### Build the Windows installer

Requirements: Windows 10/11 x64, a full JDK 25 (including `jpackage`), Gradle 9.8.0, and WiX Toolset 3.x.

Open PowerShell in the repository root and run:

```powershell
.\build-windows-exe.ps1
```

The script builds the launcher, creates the Windows installer and self-update app-image ZIP, and writes a SHA-256 checksum beside the installer. Output files are placed in `launcher\build\installer\`. It stops with a clear error if a required build tool is missing or a packaging step fails. The GitHub Actions workflow performs the same Windows packaging on a GitHub-hosted Windows runner.

### macOS and Linux packages

The Launcher macOS and Linux GitHub Actions workflow builds native Java app images with bundled runtimes on each platform. Download the matching `astrax-macos` or `astrax-linux` artifact from a successful workflow run, extract the archive, and launch AstraX. The artifact architecture is shown in its name. These builds are unsigned; macOS may require explicit approval to open the app. Native packages must be built on their target OS. Windows packaging remains in the Windows workflow.

These packages include the launcher UI and bundled Java runtime. Minecraft game runtimes are prepared per instance on install or first launch. Platform smoke tests are still required.

## Client

Initial build target: Minecraft 1.20.1, Java 17, Fabric.

```bash
gradle :client:build
```

A version is supported only after its artifact builds and passes an in-game smoke test.


## Optional Paper identity bridge

The repository includes an optional `paper-plugin/` companion for servers that want server-scoped AstraX account identity. Build it with `gradle :paper-plugin:build`, install the JAR in the Paper server's `plugins` folder, and configure its backend URL. Players sign in from the Fabric client's **AstraX Account** screen. The server validates short-lived, single-use tickets; account passwords and long-lived account tokens are not sent to the game server. See [paper-plugin/README.md](paper-plugin/README.md).

## Launcher updates

AstraX updates use a free, public JSON manifest stored in this repository at `updates/latest.json`, with packages hosted as GitHub Release assets. The desktop release workflow creates the manifest automatically after publishing all platform packages and their SHA-256 checksums. The launcher verifies each downloaded ZIP before staging a restart update. No Render service, paid hosting, database, or persistent disk is needed for updates. For testing, the feed URL can be overridden with `ASTRAX_UPDATE_FEED_URL` or `-Dastrax.update.feed.url=...`. Automatic updating requires the packaged distribution and does not replace an IDE run.


## Discord Rich Presence

Discord Rich Presence uses the configured application ID `1577832070099509268` by default. The client reports the current multiplayer server name, Minecraft version, and server address. The address is visible to people who can see the Discord activity; set `shareServerAddress=false` in `config/overdrive-discord.properties` to hide it.

The client creates `config/overdrive-discord.properties` on first launch. The `serverIconAsset`, `singleplayerIconAsset`, and `menuIconAsset` values are Discord Developer Portal Rich Presence asset keys. Discord only accepts assets uploaded to the application; Minecraft server icons cannot be uploaded dynamically through local RPC, so `server_icon` is a configurable shared image rather than each server's actual favicon. Use an asset key you have uploaded to the application's Rich Presence Art Assets.

You can still override the application ID using `OVERDRIVE_DISCORD_APP_ID` or `-Doverdrive.discord.appId=...`. The activity does not share world names, chat, coordinates, or account credentials.

## Discovery icon smoke test

After building the launcher, open Discover and search for Sodium. Verify that the official green-and-white project icon appears. Repeat in Mods, Modpacks, Resource Packs, Data Packs, and Shaders. Check that missing icons show a fallback and that search remains responsive while icons load.


## Microsoft sign-in and optional player service

Configure the Microsoft public-client application using [the setup guide](docs/MICROSOFT_AUTH_SETUP.md). AstraX uses device-code sign-in and requires an application client ID that you control; it does not use a client secret. The automatic update feed is hosted free through GitHub Releases and this repository's raw JSON file. The separate optional OverDrive player-account service is not required for Minecraft launching or launcher updates; it needs its own HTTPS hosting and persistent storage if you choose to use those account features.
