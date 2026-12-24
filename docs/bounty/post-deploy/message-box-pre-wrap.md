# Message Box Pre-wrap

Decide whether [`MessageBoxCss`](../../../koala/src/commonMain/kotlin/koala/layout/messageBox.kt) should keep `white-space: pre-wrap`. For after the deployment.

## At Hand

- `pre-wrap` keeps the line breaks of a message's text. It came in with "reorganized html components" (`cfaa545bf`, 2026-10-13).
- The report dialog shows policy texts in a message box. They are written with line breaks in `SeedPolicy`, so `wireReportDialog` joins the lines first.

## Check

The messages that rely on a break of their own, such as a server problem with several lines. Without `pre-wrap`, such a message wants its lines as separate paragraphs instead.
