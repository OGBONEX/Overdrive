# OverDrive Player Service

OverDrive account identity and shared skin/cape storage. These accounts are OverDrive identities, not verified Minecraft/Microsoft accounts.

## Local development
Python 3.11+:
```sh
python -m venv .venv
# Windows: .venv\\Scripts\\activate
# macOS/Linux: source .venv/bin/activate
pip install -r requirements.txt
uvicorn main:app --host 127.0.0.1 --port 8080
```
API docs: `http://127.0.0.1:8080/docs`.

## Routes
- `POST /v1/accounts` register (username + password, password minimum 12 characters)
- `POST /v1/sessions` sign in
- `GET /v1/me` current account
- `DELETE /v1/sessions/current` revoke current session
- `POST /v1/me/skin`, `POST /v1/me/cape` upload PNG
- `DELETE /v1/me/skin`, `DELETE /v1/me/cape` remove PNG
- `POST /v1/server-tickets` issue a one-use 60-second identity ticket (OverDrive account session required)
- `POST /v1/server-tickets/consume` consume a ticket once from the optional Paper companion plugin
- `GET /v1/launcher/latest` public launcher update manifest (configured through environment variables)
- `GET /v1/players/{uuid}` public player profile
- `GET /v1/players/{uuid}/skin`, `/cape` public images

Skin sizes: 64×64 or 64×32. Cape size: 64×32. Upload limit: 1 MB. Passwords use Argon2id via argon2-cffi; session tokens are random, stored as SHA-256 digests, and expire after 30 days.

## Deployment
Deploy behind HTTPS, set persistent `OVERDRIVE_DATA_DIR`, configure backups and provider-level rate limiting, and publish privacy/terms information before public registration. Do not expose Uvicorn directly to the internet or commit credentials/player data.

This is source code only: no production service is deployed, and the launcher/Fabric client are not connected yet.


The optional Paper companion plugin validates one-use tickets through these routes. Tickets expire after 60 seconds and are consumed once; never send account passwords or long-lived session tokens through Minecraft plugin messaging. Set `OVERDRIVE_LAUNCHER_VERSION`, `OVERDRIVE_LAUNCHER_URL`, `OVERDRIVE_LAUNCHER_SHA256` and optionally `OVERDRIVE_LAUNCHER_NOTES` to enable launcher updates. Downloads must be hosted over HTTPS.


### Launcher update feed configuration

Set `OVERDRIVE_LAUNCHER_VERSION` and optionally `OVERDRIVE_LAUNCHER_NOTES`. For platform-specific self-update packages, set `OVERDRIVE_LAUNCHER_DOWNLOADS` to a JSON object, for example:

```json
{
  "windows-x64": {"downloadUrl": "https://downloads.example.com/AstraX-windows-update.zip", "sha256": "<64-character-sha256>"},
  "macos-intel-x64": {"downloadUrl": "https://downloads.example.com/AstraX-macos-intel-update.zip", "sha256": "<64-character-sha256>"},
  "macos-arm64": {"downloadUrl": "https://downloads.example.com/AstraX-macos-arm64-update.zip", "sha256": "<64-character-sha256>"},
  "linux-x64": {"downloadUrl": "https://downloads.example.com/AstraX-linux-x64-update.zip", "sha256": "<64-character-sha256>"},
  "linux-arm64": {"downloadUrl": "https://downloads.example.com/AstraX-linux-arm64-update.zip", "sha256": "<64-character-sha256>"}
}
```

Each URL must be HTTPS and each digest must be the exact SHA-256 of that platform's `*-update.zip` app-image package. The launcher selects the matching platform automatically. For a single-package feed, the legacy `OVERDRIVE_LAUNCHER_URL` and `OVERDRIVE_LAUNCHER_SHA256` variables are still accepted. The backend returns HTTP 503 until a version and at least one valid package are configured.


See [DEPLOYMENT.md](DEPLOYMENT.md) for the Render Blueprint and automatic GitHub Release update feed. Once a complete desktop release with platform update ZIPs and SHA256SUMS.txt is published, the feed discovers its verified packages automatically; environment-variable overrides remain available.
