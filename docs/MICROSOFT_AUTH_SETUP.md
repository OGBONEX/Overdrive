# Microsoft sign-in setup for AstraX

AstraX uses Microsoft's official device-code flow. It does not collect or store a Microsoft password, and Minecraft access and refresh tokens stay in launcher memory.

## Register the public client

1. Open the [Microsoft Entra admin center](https://entra.microsoft.com/) and sign in with an account allowed to create app registrations.
2. Open **Identity → Applications → App registrations → New registration**.
3. Name it **AstraX Launcher**.
4. Under supported account types, choose **Personal Microsoft accounts only** or **Accounts in any organizational directory and personal Microsoft accounts**.
5. Register the application. No redirect URI is required for the device-code flow.
6. Copy the **Application (client) ID**. Do not create or share a client secret.
7. Open **Authentication** for the app. Under **Advanced settings**, enable **Allow public client flows**, then save.
8. In AstraX, open **Accounts**, paste the Application (client) ID, save it, and choose **Sign in with Microsoft**.
9. Open the Microsoft device-login page shown by AstraX, enter the one-time code shown in the launcher, and approve the request. AstraX then checks Xbox access, Minecraft Java ownership, and your profile.

Only use a client ID from an app registration you control or are authorized to use. Never paste passwords, one-time device codes, access tokens, or client secrets into chat or source control.

## Successful test

- Accounts displays the Minecraft Java profile name and UUID.
- Closing and reopening AstraX signs you out again because tokens are intentionally memory-only.
- Launching a game uses the authenticated Minecraft profile.
- An account without Minecraft Java entitlement receives a clear ownership message.

A real sign-in and game launch must be completed on a computer with a Microsoft account that owns Minecraft Java Edition. CI cannot approve a personal Microsoft login on your behalf.
