# OverDrive Launcher

A standalone Minecraft Java launcher with a Modrinth-inspired workflow and visual language. It is an independent desktop app, not an in-game ClickGUI.

## Windows installer

The Windows CI job packages the launcher as a per-user Windows installer (OverDrive-0.1.0.exe) using the JDK jpackage tool. The installer bundles its Java runtime, creates Start Menu and optional desktop shortcuts, and does not require the user to install Java separately.

The generated installer is published as the GitHub Actions artifact overdrive-launcher-windows-exe. The installer is not code-signed yet, so Windows may show an unknown-publisher warning.

## Minecraft versions

The launcher reads Mojang's official version manifest dynamically. Instance creation and the Modrinth version filter include official Minecraft Java releases from 1.20 onward. Fabric installation checks Fabric Meta for a compatible loader before running the official Fabric installer. Fabric installation availability depends on Fabric publishing a loader for the selected Minecraft version.

This does not mean the OverDrive Fabric client mod itself is already ported to every Minecraft release. The current client source is still a Minecraft 1.20.1 build. Each later Minecraft version needs a compatible client build and API/mixin port before its OverDrive JAR can be marked supported. The launcher must not install the 1.20.1 JAR into a different Minecraft version.

## Accounts and authentication

The Accounts page keeps two identities separate:

- **Microsoft/Minecraft account** — official Microsoft device-code OAuth, followed by Xbox Live, XSTS, Minecraft Services entitlement, and Java profile checks. The launcher never asks for a Microsoft password. Access tokens remain in memory for the current launcher session and are not written to preferences.
- **OverDrive account** — used by the online player profile service for shared skins and capes. It does not prove ownership of a Minecraft account and is not a substitute for Microsoft sign-in.

Microsoft OAuth requires a public-client application ID registered by the OverDrive application owner. The app must allow personal Microsoft accounts and the device-code public-client flow. Configure the client ID in Accounts; do not add a client secret to the launcher. The flow cannot complete until the owner supplies a valid registered client ID.

## UI sections

- **Discover** — searchable Modrinth project catalogue.
- **Modpacks, Mods, Resource Packs, Shaders** — browse by project type.
- **My Library** — saved projects.
- **Instances** — create and organise isolated local profiles with separate mods, resource packs, and config folders.
- **Accounts** — Microsoft/Minecraft sign-in and separate OverDrive account profiles.
- **Settings** — launcher and account preferences.
- **First-run tour** — a short Next-driven introduction shown once.
- **Fabric setup** — install the official Fabric client profile into an instance.

## Run from source

Requires JDK 25 and Gradle:

    gradle :launcher:run

## Current implementation status

Implemented: desktop UI, Modrinth search API integration, project cards that open the canonical Modrinth page, local instance creation, per-instance folder structure, official Minecraft version discovery, Fabric loader availability checks, automatic launcher update checking, staged updates for packaged distributions, Microsoft device-code authentication and Minecraft Java entitlement/profile validation, and OverDrive account sign-in.

Not implemented yet: complete authenticated Minecraft game launching and end-to-end launch-session refresh/expiry handling. Microsoft sign-in is a working authentication foundation, but it is not yet connected to a native game-launch pipeline. The launcher does not bundle or redistribute Minecraft game files.
