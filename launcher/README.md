# OverDrive Launcher

A standalone Minecraft Java launcher with a Modrinth-inspired workflow and visual language. It is an independent desktop app, not an in-game ClickGUI.

## Windows installer

The Windows CI job packages the launcher as a per-user Windows installer (OverDrive-0.1.0.exe) using the JDK jpackage tool. The installer bundles its Java runtime, creates Start Menu and optional desktop shortcuts, and does not require the user to install Java separately. The installer is not code-signed yet, so Windows may show an unknown-publisher warning. CI also publishes a Windows app-image ZIP for the in-app updater; the update feed must point to that ZIP and provide its SHA-256 digest. The installer artifact includes a `.sha256` checksum file. You can start a fresh package build manually from the GitHub Actions **Launcher build** workflow using **Run workflow**.

## Minecraft versions

The launcher discovers official Minecraft Java releases from 1.20 onward and checks Fabric loader availability. OverDrive's Fabric client uses separate version-specific builds. Current CI targets are 1.20.1, 1.20.4, 1.20.5, 1.20.6, 1.21.1, 1.21.4, 1.21.5, 1.21.8, and 1.21.11. The separate Minecraft 26.x port remains outstanding. A target is not promoted to supported until CI and live-game smoke tests pass. See docs/version-support.md.

## Accounts and authentication

The Accounts page keeps two identities separate:
- **Microsoft/Minecraft account** — official Microsoft device-code OAuth, followed by Xbox Live, XSTS, Minecraft Services entitlement, and Java profile checks. The launcher never asks for a Microsoft password. Access tokens remain in memory for the current launcher session and are not written to preferences.
- **OverDrive account** — used by the online player profile service for shared skins and capes. It does not prove ownership of a Minecraft account and is not a substitute for Microsoft sign-in.

Microsoft OAuth requires a public-client application ID registered by the OverDrive application owner. Configure it in Accounts; do not add a client secret to the launcher.

## Run from source

Requires JDK 25 and Gradle:

    gradle :launcher:run

## Current implementation status

Implemented: desktop UI, Modrinth search, local instances, instance ZIP backup export, official version discovery, Fabric availability checks, automatic and manual launcher update checks with SHA-256 verification and staged Windows app-image replacement, instance backup import/export, Microsoft device-code authentication and Minecraft Java entitlement/profile validation, OverDrive account sign-in, and version-specific client build targets listed in docs/version-support.md.

Still outstanding: complete authenticated native Minecraft game launching, token refresh/expiry handling, 1.21.11 and 26.x client ports, and live gameplay smoke tests for the online skins/capes system.


## Discord Rich Presence

The launcher connects to the Discord desktop client using local IPC and uses application ID `1577832070099509268`. Its activity follows the current launcher page, including Discover, Mods, Modpacks, Resource Packs, Shaders, My Library, Instances, Accounts, Player, and Settings. Active searches temporarily show `Searching {section}` and the search term. Discord must be running on the same computer. This is optional and does not affect launcher operation.
