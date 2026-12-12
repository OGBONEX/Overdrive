# Architecture

## Repository layout

- `client/` — Fabric client mod and Minecraft-facing code.
- `launcher/` — independent desktop launcher project (implementation follows the client foundation).
- `docs/` — engineering notes and compatibility policy.

## Client boundaries

Minecraft-facing code stays inside the Fabric client module. Reusable client concepts live in focused packages such as `module` and `gui`; version-specific Minecraft API calls should be kept behind small adapters as additional game-version targets are introduced.

The module registry owns module identity and registration. Individual modules own their enable/disable lifecycle. UI code reads module state instead of duplicating it.

## Engineering rules

- Prefer small classes with one clear responsibility.
- Keep UI rendering separate from module behaviour.
- Validate module identifiers and reject duplicate registrations.
- Avoid hidden global state beyond the client entrypoint's owned services.
- Do not add a dependency unless the feature needs it.
- A feature is not complete until it builds and has been exercised in-game.


## Optional server identity bridge

The Fabric client signs in directly to the OverDrive account service and obtains a 60-second single-use ticket when it joins a server advertising `overdrive:identity`. The optional Paper companion consumes that ticket through the backend and broadcasts the account UUID associated with the player's Minecraft connection UUID. Tickets are hashed in storage, single-use, and never expose the long-lived account token to the server. This is server-scoped identity, not Minecraft account verification. Server operators control plugin messages, so clients must treat received mappings as assertions from that server.

## Launcher auto-updates

The backend can publish one current launcher distribution through environment-configured metadata. The launcher requires HTTPS, checks the archive SHA-256, rejects unsafe ZIP paths and oversized archives, stages the extracted distribution, and restarts through an OS-specific helper. The feed must be configured and the launcher must be installed from its packaged distribution.
