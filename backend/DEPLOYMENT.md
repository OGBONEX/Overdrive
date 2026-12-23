# Deploy the AstraX service and launcher update feed

The repository includes a Render Blueprint at the root (render.yaml).

1. Push the repository to GitHub.
2. In Render, choose **New → Blueprint**, connect **OGBONEX/Overdrive**, and select the repository.
3. Review the Blueprint before applying it. It creates a web service and a persistent 1 GB disk. Render's persistent disk requires a paid service plan, so review the current plan and cost before confirming.
4. Wait for deployment to become healthy. The health endpoint is https://YOUR-SERVICE.onrender.com/health.
5. In AstraX, open **Accounts → AstraX player service**, replace the local URL with your HTTPS service URL, and save it.
6. The /v1/launcher/latest endpoint discovers the newest AstraX GitHub release containing platform update ZIPs and SHA256SUMS.txt. It only returns packages with a matching 64-character SHA-256. No manually maintained download URL is needed after a complete release is published.

The persistent disk stores SQLite data and player images. Keep the disk attached, configure backups, and review rate limiting and privacy information before allowing public registrations.

## Release requirements

The desktop release workflow must finish successfully for all platform jobs. Each release needs its platform update ZIPs and SHA256SUMS.txt. The feed ignores incomplete releases and returns HTTP 503 until it finds a complete release with verified packages.

## Smoke tests

- GET /health returns {"status":"ok"}.
- GET /v1/launcher/latest returns a version and downloads object after a complete desktop release exists.
- Each platform URL must be HTTPS and each SHA-256 must contain 64 hexadecimal characters.
- In a packaged AstraX install, open Settings → Updates → Check for updates. IDE runs cannot replace themselves.
