# Website accounts

The account page uses Cloudflare Access as the identity gateway. It creates a D1 account record on first authenticated visit. This is not Minecraft/Microsoft authentication.

## Setup required
1. Run accounts.sql and staff-roles.sql on the D1 database bound as TICKETS_DB. Existing ticket setup remains unchanged.
2. Configure a Cloudflare Access self-hosted application covering /account/login and /api/account on the production hostname, with the same application audience. Do not protect /account itself; it is the public landing page. Ensure both protected paths require authentication.
3. Configure an identity provider offering Google and Discord sign-in in your Access organization. Discord may require a compatible identity broker; configure and test the broker and verified email claims before enabling it. Only enable providers you trust to verify email ownership. Configure the Access policy for the intended public users. Provider credentials must stay in the identity provider configuration, not in the repository.
4. Set ACCOUNT_ACCESS_AUD to the new Access application audience and ACCESS_TEAM_DOMAIN to the existing team domain in Pages environment variables. Keep staff Access application and ACCESS_AUD separate.
5. Deploy and test both providers, first sign-in, returning sign-in, sign-out and staff access. Preview deployments need their own matching configuration.

Accounts are keyed by verified email. Different providers with the same verified email share a record; different emails create separate accounts. Staff roles remain owner-controlled. This feature does not yet provide profile editing or launcher login.
