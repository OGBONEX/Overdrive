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

The launcher currently includes Modrinth discovery, project downloads into instances, instance creation/import/export/duplication/repair, Fabric installation, account/player panels, settings, update checking, and Discord Rich Presence. Full Microsoft/Xbox/Minecraft authentication and end-to-end native Minecraft launching are not complete yet; those features must not be considered ready until the official sign-in flow and launch/session validation are implemented and tested.

### Build the Windows installer

Requirements: Windows 10/11 x64, a full JDK 25 (including `jpackage`), Gradle 9.8.0, and WiX Toolset 3.x.

Open PowerShell in the repository root and run:

```powershell
.\build-windows-exe.ps1
```

The script builds the launcher, creates the Windows installer and self-update app-image ZIP, and writes a SHA-256 checksum beside the installer. Output files are placed in `launcher\build\installer\`. It stops with a clear error if a required build tool is missing or a packaging step fails. The GitHub Actions workflow performs the same Windows packaging on a GitHub-hosted Windows runner.

### macOS and Linux packages

The Launcher macOS and Linux GitHub Actions workflow builds native Java app images with bundled runtimes on each platform. Download the matching `overdrive-macos` or `overdrive-linux` artifact from a successful workflow run, extract the archive, and launch OverDrive. The artifact architecture is shown in its name. These builds are unsigned; macOS may require explicit approval to open the app. Native packages must be built on their target OS. Windows packaging remains in the Windows workflow.

These packages cover the launcher UI, not a guarantee of full Minecraft compatibility: Microsoft sign-in and native game launching remain incomplete. Platform smoke tests are still required.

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

Discord Rich Presence uses the configured application ID `1577832070099509268` by default. The client reports the current multiplayer server name, Minecraft version, and server address. The address is visible to people who can see the Discord activity; set `shareServerAddress=false` in `config/overdrive-discord.properties` to hide it.

The client creates `config/overdrive-discord.properties` on first launch. The `serverIconAsset`, `singleplayerIconAsset`, and `menuIconAsset` values are Discord Developer Portal Rich Presence asset keys. Discord only accepts assets uploaded to the application; Minecraft server icons cannot be uploaded dynamically through local RPC, so `server_icon` is a configurable shared image rather than each server's actual favicon. Use an asset key you have uploaded to the application's Rich Presence Art Assets.

You can still override the application ID using `OVERDRIVE_DISCORD_APP_ID` or `-Doverdrive.discord.appId=...`. The activity does not share world names, chat, coordinates, or account credentials.

## Discovery icon smoke test

After building the launcher, open Discover and search for Sodium. Verify that the official green-and-white project icon appears. Repeat in Mods, Modpacks, Resource Packs, Data Packs, and Shaders. Check that missing icons show a fallback and that search remains responsive while icons load.
