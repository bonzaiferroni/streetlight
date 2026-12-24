# Support Mode

Sort each kind of communication into **email**, sent out of the site through Postmark, and **mail**, read in an inbox on the site (terms in `docs/english-style.md`). The leaning: every email also leaves a mail, and a mail need not send an email.

## At Hand

The server sends five emails today, each through `client.postmark.sendEmail`, and none leaves a mail:

| Email | Service | Sent to |
|---|---|---|
| Password reset | `PasswordResetService` | The account's email |
| Password changed | `ChangePasswordService` | The account's email |
| Email verification | `EmailVerificationService` | The new address |
| Email changed | `EmailVerificationService` | The old address |
| Your Streetlight account is locked | `AccountLockdownService` | The account's email |

Venue claims add a sixth: the **support email** to `appEmail.support` on each new host claim (Venue claims bounty, maiden voyage). Messages between streetlighters are chats (`MessageTable`, `ChatTable`), not mail.

## Shape

- A table of the kinds of communication, each marked email and mail, mail only, or email only, with the reason when a kind breaks the leaning.
- Mail for an admin, such as the claim notice, read in an inbox on the site, so support needs no outside inbox to keep order.
- Whether mail is its own table or a kind of chat from a daemon.

## Reefs

- A mail copy of a password reset or a verification must not carry the link or token, or a session alone could use it.
- A locked account cannot sign in to read its mail, so the lockdown email has no useful mail.
- "Email changed" goes to the old address, and its mail goes to the account, which the new owner of the session may hold.
