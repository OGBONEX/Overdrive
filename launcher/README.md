# OVERDRIVE Launcher

The launcher will live in this repository as an independent application. Its implementation is intentionally scheduled after the client foundation so its runtime, packaging, and update model can be selected deliberately rather than introducing an unnecessary UI framework now.

Planned responsibilities:

- Manage Minecraft Java installations and game profiles.
- Install and update Fabric Loader for supported game versions.
- Manage client mods and resource packs per profile.
- Launch the selected profile with user-controlled memory and JVM settings.
- Discover and update OVERDRIVE Client releases.

The launcher must use the official Minecraft account flow and must never store account passwords or session tokens in project configuration files.
