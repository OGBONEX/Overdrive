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

## Optional server identity bridge

The Fabric client signs in directly to the OverDrive account service and requests a 60-second single-use ticket once the server has advertised the `overdrive:identity` plugin channel. Minecraft 1.20.1–1.20.4 use the legacy Identifier/PacketByteBuf networking API; Minecraft 1.20.5–1.21.11 use a registered CustomPayload/PacketCodec implementation. Both implementations retain the same VarInt-length-prefixed UTF-8 message layout expected by the Paper companion. The client retries channel detection after joining, so a late channel announcement does not silently skip the handshake. The optional Paper companion consumes that ticket through the backend and associates the OverDrive account UUID with the sender's actual Minecraft connection UUID.

The Paper companion caches verified mappings for the current server session, sends existing mappings to players who join later, and broadcasts mapping removal when a verified player disconnects. Tickets are hashed in storage, single-use, and never expose the long-lived account token to the server. This is server-scoped identity, not Minecraft account verification. Server operators control plugin messages, so clients must treat received mappings as assertions from that server.

## Launcher auto-updates

The backend can publish one current launcher distribution through environment-configured metadata. The launcher requires HTTPS, checks the archive SHA-256, rejects unsafe ZIP paths and oversized archives, stages the extracted distribution, and restarts through an OS-specific helper. The feed must be configured and the launcher must be installed from its packaged distribution.


## Optional Discord Rich Presence

The Fabric client exposes a separate optional Discord RPC entrypoint. It connects to Discord's local IPC endpoint and periodically publishes only the generic activity title and whether the player is in a menu or in-game. It never publishes server addresses, world names, coordinates, chat, or OverDrive/Microsoft credentials. The feature is disabled unless a valid Discord Application ID is supplied through `OVERDRIVE_DISCORD_APP_ID` or the `overdrive.discord.appId` JVM property. The worker is daemonized and reconnects in the background so Discord availability cannot block client ticks.
