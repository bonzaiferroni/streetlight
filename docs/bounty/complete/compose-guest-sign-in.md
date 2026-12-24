# Compose Guest Sign In

A guest account on the app is kept by the server's guest cookie, set on the login path when the guest is created. Once the guest signs out, the app offers no way back in, so the account is lost to the device until it expires.

The web's sign-in form checks for a guest kept on the device (`UserApi.Login.CheckGuest`) and offers to sign back in as that guest (`guestSignInForm`, a `LoginRequest` with the guest's username and no password).

## Wanted

- The star menu's sign-in form shows the kept guest, read through `checkGuest`, with a button to sign in as them.
- The guest cookie survives in the app's cookie file, as the session cookie does.

## Open

- The structure the app needs first, such as an account panel or guest upgrade, is not yet charted.
