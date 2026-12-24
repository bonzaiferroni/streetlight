# Compose Account Deletion

Bring the app in line with account deletion on the web. The app is not part of the launch, and this comes before it ships: its guests are already swept after 30 idle days, with no way to opt out.

## At Hand

The server and the API client are done: `Api.AccountAction.UpdateSweepPosts` and `DeleteAccount`, and `Account.sweepPostsOnDelete`. The web shows the shape: `deleteAccountForm.kt`, `welcome.kt` and `AccountEditor.kt`.

## Steps

1. `AccountEditor` (compose): the opt-out, saved as it is set, and the deletion with a password unless the account is a guest's.
2. A "Delete account" section in `StarConfigScreen`, for guests and registered users.
3. The welcome after sign-up, for a guest and a registered user, from `AccountForms.kt`.
4. A link to the policy section, "Deleting your account".
5. The guest's token kept on the device is cleared when the account is deleted.
6. A comment without an author reads "Someone", and "[deleted]" when `isDeleted`.
