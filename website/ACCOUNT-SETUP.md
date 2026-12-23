# Website accounts

The account page uses Cloudflare Access as the identity gateway. It creates a D1 account record on first authenticated visit. This is not Minecraft/Microsoft authentication.

## Setup required
1. Run accounts.sql and staff-roles.sql on the D1 database bound as TICKETS_DB. Existing ticket setup remains unchanged.
2. Configure a Cloudflare Access self-hosted application covering /account/login and /api/account on the production hostname, with the same application audience. Do not protect /account itself; it is the public landing page. Ensure both protected paths require authentication.
3. Configure an identity provider offering Google and Discord sign-in in your Access organization. Discord may require a compatible identity broker; configure and test the broker and verified email claims before enabling it. Only enable providers you trust to verify email ownership. Configure the Access policy for the intended public users. Provider credentials must stay in the identity provider configuration, not in the repository.
4. Set ACCOUNT_ACCESS_AUD to the new Access application audience and ACCESS_TEAM_DOMAIN to the existing team domain in Pages environment variables. Keep staff Access application and ACCESS_AUD separate.
5. Deploy and test both providers, first sign-in, returning sign-in, sign-out and staff access. Preview deployments need their own matching configuration.

Accounts are keyed by verified email. Different providers with the same verified email share a record; different emails create separate accounts. Staff roles remain owner-controlled. This feature does not yet provide profile editing or launcher login.

## Shared Minecraft cosmetics

1. Apply `minecraft-cosmetics.sql` to the same D1 database bound as `TICKETS_DB`.
2. Configure the account Access application to cover `/api/account/cosmetics` as well as `/api/account` and `/account/login`, using the same audience. Leave `/api/cosmetics/*` public so compatible clients can read published textures.
3. Sign in on the website, open Settings > Minecraft, enter your Minecraft name, upload a 64×64 skin and/or 64×32 cape, and save. These images and the name are public to anyone who queries the name.
4. Launch Minecraft with the matching Minecraft profile name and a compatible OverDrive Fabric client. Other players need the compatible client too. The client fetches cosmetics from the website; changes may take up to five minutes to refresh. Vanilla clients do not display these textures.

Important: website accounts and Microsoft accounts are separate. A name is a unique OverDrive alias, not proof of ownership of a Minecraft account. Name squatting is possible. Verify Minecraft ownership before opening this feature to public registration. This is not an official Minecraft skin or cape service. Do not use it to claim ownership or impersonate another player.

The shared client and 1.21–1.21.11 renderer sources have integration changes; other version ports require separate work and all builds need testing. The existing optional server identity bridge is separate. Deployment and end-to-end testing are still required.


## Skin Studio shared storage

The public Skin Studio saves named profiles through `/api/profiles`. It uses the Cloudflare Pages `PROFILES` KV binding when one is configured. Otherwise it automatically uses the existing `TICKETS_DB` D1 binding and creates its own `astrax_public_profiles` table on first use. No extra SQL migration is required for this fallback. Make sure `TICKETS_DB` is bound to the Pages project in both production and preview environments.

These are public, unverified profile names: anyone can look up a name and replace its published skin or cape. A name is not proof of Minecraft account ownership. Do not use this feature to claim ownership of another player's identity.
