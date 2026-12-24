# Check Username at Sign-Up

A taken username is reported when the form is sent, not while it is typed.

## Settled

- No live check: the server's `Authorizer.getUsernameProblem` refuses a taken name with "That username is unavailable.", which `createAccount` delivers to the message box by the sign-up button. Worded so it doesn't lean on "taken"; reserved names may join it later.
- `UserApi.CheckUsernameExists` scuttled, with its client call and the sandbox's use of it.
- `flowVisibility` no longer runs inside a view transition: it dropped the sign-in dialog's backdrop blur on every toggle.
