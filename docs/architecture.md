# Architecture

## Repository layout

- client/ — Fabric client mod and Minecraft-facing code.
- launcher/ — independent desktop launcher project.
- docs/ — engineering notes and compatibility policy.

## Client boundaries

Minecraft-facing code stays inside the Fabric client module. Reusable client concepts live in focused packages; version-specific Minecraft API calls should be kept behind small adapters as additional game-version targets are introduced.

A feature is not complete until it builds and has been exercised in-game.

## Engineering rules

- Prefer small classes with one clear responsibility.
- Keep UI rendering separate from module behaviour.
- Validate identifiers and reject duplicate registrations.
- Avoid hidden global state beyond the entrypoint's owned services.
- Do not add a dependency unless the feature needs it.
- Do not advertise a Minecraft version as supported until its dedicated build and smoke test pass.

## Microsoft/Minecraft authentication

The launcher uses Microsoft's public-client device-code OAuth flow. It exchanges the Microsoft access token with Xbox Live, obtains an XSTS token, exchanges that identity with Minecraft Services, then checks Java Edition entitlements and the player profile. The launcher never collects a Microsoft password and does not store Microsoft access or refresh tokens in preferences. The Minecraft access token is held in process memory for the current session.

A public-client application ID must be registered by the OverDrive application owner and configured in the Accounts page. No client secret belongs in the desktop launcher. Authentication is not the same as launching the game; a native launch pipeline still needs to consume the authenticated Minecraft session and handle token expiry/refresh.


## Launcher auto-updates

The backend can publish one current launcher distribution through environment-configured metadata. The launcher requires HTTPS, checks the archive SHA-256, rejects unsafe ZIP paths and oversized archives, stages the extracted distribution, and restarts through an OS-specific helper. The feed must be configured and the launcher must be installed from its packaged distribution.
