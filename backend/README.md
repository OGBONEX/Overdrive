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
- `GET /v1/players/{uuid}` public player profile
- `GET /v1/players/{uuid}/skin`, `/cape` public images

Skin sizes: 64×64 or 64×32. Cape size: 64×32. Upload limit: 1 MB. Passwords use Argon2id via argon2-cffi; session tokens are random, stored as SHA-256 digests, and expire after 30 days.

## Deployment
Deploy behind HTTPS, set persistent `OVERDRIVE_DATA_DIR`, configure backups and provider-level rate limiting, and publish privacy/terms information before public registration. Do not expose Uvicorn directly to the internet or commit credentials/player data.

This is source code only: no production service is deployed, and the launcher/Fabric client are not connected yet.
