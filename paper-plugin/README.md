# OverDrive Paper identity bridge

This optional Paper plugin lets OverDrive Fabric clients share a server-scoped OverDrive account identity.

## Build
Run:
```sh
gradle :paper-plugin:build
```
The plugin JAR is written to `paper-plugin/build/libs/`. Put it in the Paper server's `plugins` folder and restart the server.

## Configure
Edit `plugins/OverDrive/config.yml` and set `backend-url` to the HTTPS URL of your deployed OverDrive backend. Restart the server.

## How it works
1. A player signs in to their OverDrive account in the Fabric client's title screen.
2. On joining a server, the client requests a one-use 60-second ticket from the OverDrive backend.
3. The client sends only that short-lived ticket over the `overdrive:identity` plugin channel.
4. Paper consumes the ticket with the backend. The backend invalidates it and returns the OverDrive player UUID.
5. Paper broadcasts a server-scoped mapping between that connection's Minecraft UUID and OverDrive UUID to clients running the mod.

Passwords and long-lived account session tokens are never sent to the Minecraft server. The Paper plugin is optional; unmodified servers continue to work without identity sharing.

**Trust boundary:** identity mappings are validated by the backend at ticket redemption, but the Minecraft server controls plugin messages and can forge or withhold mappings. Clients should treat mappings as assertions from that server, not as proof of a Minecraft/Microsoft account identity. This does not yet replace Minecraft skin rendering or verify Minecraft account ownership.
