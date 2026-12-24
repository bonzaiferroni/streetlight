# Dev Email Log

A development build logs each email in place of sending it, so walks, staged demos and tests of the site by hand send nothing out. Decided 2026-12-23 on the moon voyage (Moon Question 1, "Aye, as recommended"), after the guest venue walk's claim emailed the real support address.

## At Hand

- `serverModule.kt:34` binds `PostmarkEmailClient` as `EmailClient` in every build mode.
- `EmailClient` is one call, `sendEmail(email): SendEmailResult`; `SendEmailResult` carries `to`, `submittedAt`, `messageId`, `errorCode` and `message`.
- The tests already replace it with `TestEmailClient`, which delivers to an `EmailRouter`.
- `env.buildMode` tells Development from Production, as `initDb` reads it.

## Shape

- `LogEmailClient` in `streetlight.server.external`: logs the email's to, subject and text body at INFO, and answers `SendEmailResult` with `errorCode = 0` and a `messageId` of its own, so callers carry on as after a send.
- `serverModule` binds `LogEmailClient` when `buildMode` is Development, and `PostmarkEmailClient` otherwise.
- A link in an email, such as a password reset, is then read from `logs/devServer/server.log`, which a walk can do as well.

## Question

1. Should a development build be able to send for real when asked, as to try the look of an email in an inbox? Recommendation: an env key, `SEND_EMAIL_IN_DEV`, off unless set.
