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
