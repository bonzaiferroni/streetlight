# Talent Dash

A `Talents` tab on the star's dashboard, built as `sellerDash` is: a config model whose state carries a `focus`, showing the list while it is `null` and the editor in its place otherwise.

## Shape

- `StarDashTab.Talents`, after `ECommerce`.
- `TalentConfig` (`streetlight.web.model`): the star's talents and the `focus`, a `TalentEdit?`. `startNewTalent`, `startTalentEdit`, `cancelFocus`, `finishTalentEdit`, as `Merchant` has for offerings.
- `TalentEditor` (`streetlight.web.model`): the fields of a `TalentEdit`, and `submitSuspend` through `api.user.editTalent`.
- `talentDash` (`streetlight.web.view`): a `flowBlock` over the focus. `null` shows a `dashSection` of the talents with a "New" action; a `TalentEdit` shows the `talentEditForm` under a "back" action.
- `talentEditForm` replaces the commented-out `editTalentForm`.

## Steps

1. 🍻 `StarDashTab.Talents`.
2. 🍻 `TalentLevel` and `TalentTag` become `Labeled`, for `dropMenu` and the tag checkboxes.
3. 🍻 `TalentConfig`.
4. 🍻 `TalentEditor`.
5. 🍻 `talentDash` and `talentEditForm`; `editTalentForm.kt` removed.
6. 🍻 Tab wired in `viewStarDash`.
7. 🍻 Compile.

## Decisions

- `focus` is typed `TalentEdit?`, since a talent has only one kind of edit; `Merchant`'s is `Any?` because it holds two.
- A talent's row is built in the view rather than with `dashEntity`, since `Talent` is not an `Entity`.
- `imageUrl` is left out of the form; `ImageEditor` works on `Image`, and talent images wait on the UI overhaul.
- The tags are a wrapping row of checkboxes, one per `TalentTag`. A placeholder until the overhaul: there are over a hundred.
- A blank name is refused in `submitSuspend`. `TalentEdit` has no validity of its own.
- The year started is held as text; a value that is not a number keeps the last good year.
