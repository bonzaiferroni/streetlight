# Input Height

A standard height for single-line fields, for after the deployment. A button is 40px, 5 units, and a field beside it is 42.64px, so a row that stretches its items stretches the button.

## At Hand

The rule is in `StylesCss.kt` (`koala.modifier`). The height is the sum of 24.64px for a line of text (17.6px at 1.4), 16px of padding and 2px of border.

- Fields were first written with a 24px line, for 40px and a border outside it.
- `064076d2e`, "iterate on comments" (2026-04-25), gave them the paragraph's text size and line height.

`usernameSection` in `registrationForm.kt` aligns its row to the center, which keeps its button at 40px meanwhile.

## Shape

`height: calc(Unit * 5)` on the single-line inputs, and not on `textarea`. The border is inside it, since the reset sets `border-box`. The text size stays as it is, and the height no longer depends on it.

## Check

Fields with an icon, a suffix or a count, the search field, date and time fields in Firefox, and the 87.5% root size on narrow screens. Compose fields should follow the same height.
