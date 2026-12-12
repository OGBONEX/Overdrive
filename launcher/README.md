# OverDrive Launcher

A standalone Minecraft Java launcher with a Modrinth-inspired workflow and visual language. It is an independent desktop app, not an in-game ClickGUI.

## UI sections

- **Discover** — searchable Modrinth project catalogue.
- **Modpacks, Mods, Resource Packs, Shaders** — browse by project type.
- **My Library** — reserved for saved projects.
- **Instances** — create and organise isolated local profiles with separate mods, resource packs, and config folders.
- **Accounts** — create local launcher profiles; Microsoft sign-in is listed as coming later.\n- **Settings** — launcher and account preferences.\n- **First-run tour** — a short Next-driven introduction shown once.\n- **Fabric setup** — install the official Fabric client profile into an instance.

## Run

Requires JDK 25 and Gradle:

```bash
gradle :launcher:run
```

## Current implementation status

Implemented: desktop UI, Modrinth search API integration, project cards that open the canonical Modrinth page, local instance creation, and per-instance folder structure.

Not implemented yet: Microsoft authentication, full Minecraft game launching, and saved-library persistence. Automatic launcher update checking and staged installation are implemented for packaged distributions, once the backend update feed is configured. Those features must be completed and tested before this is described as a full replacement launcher.

Authentication must use Microsoft's official sign-in flow. Never store account passwords or access tokens in plain-text configuration files. The launcher does not bundle or redistribute Minecraft game files.
