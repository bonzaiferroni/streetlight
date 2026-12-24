# Scuttle Password Obfuscation

Passwords are scrambled before they are sent and unscrambled on arrival. Consider dropping this, so a password is sent as it is, over HTTPS.

## At Hand

`Password.obfuscatePassword` and `String.deobfuscatePassword` (kampfire, `Password.kt`) apply an XOR with a fixed character.

| Side | Where |
|---|---|
| Sends | `CredentialStore`, `UserCreator` and `AccountEditor` (web), `passwordResetMain` (web, standalone), `StarSession`, `UserCreator` and `AccountEditor` (compose), `UserInitService` (klutch), `UserContext` (pondui) |
| Receives | `Authorizer` (klutch), `serveSession`, `serveAccountActions`, `ChangePasswordService`, `ChangeEmailService` and `PasswordResetService` (server) |
| DTOs, each holding the scrambled text as a `String` | `LoginRequest`, `SignUpRequest`, `AccountUpgradeRequest`, `PasswordChange`, `PasswordVerification`, `EmailChange`, `PasswordResetRequest` |

## The Case

- It was a redundancy measure: the password should never appear as plain text anywhere, such as in a log.
- It does not hide the password from an attacker. The rule is public, in our own JavaScript. HTTPS is what protects the password on its way.
- It buys little, and now with some cost. Anyone who writes their own client must know an undocumented rule, or is refused with nothing to tell them why. Third party clients would want it gone.
- The protection it does give can live on the server, at no cost to a caller.

## Proposed Shape

1. `Password.toString()` returns `***`, so a password that reaches a log is redacted.
2. The DTOs hold a `Password` rather than a `String`, so their own `toString` is redacted too.
3. Both functions and every call to them are removed, in one change across client and server.
4. Check that no log, trace or error report writes a request body.
5. The server tests send plain passwords.

## Timing

The two sides must change together. A client from before the change would fail to sign in: a browser tab left open, a cached bundle, or an installed app. Before launch there are no such clients, so the change is cheapest then.

## Not Affected

Agents sign in with a key, sent as a bearer token. It earns its keep apart from this: no sign-in step, safer to leak than a password, and shut off at once.
