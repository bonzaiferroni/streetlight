# Markdown Editor (Compose)

Picking up the compose `MarkdownEditor` (`compose/src/commonMain/kotlin/streetlight/compose/view/MarkdownEditor.kt`) and its `MarkdownStyler` (`streetlight.compose.markdown`).

## Where It Stands

- A `BasicTextField` over the raw markdown, styled by a `VisualTransformation` with an identity offset mapping.
- `MarkdownStyler` splits the text into chunks at blank lines, a fenced code block held whole, parses only unseen chunks with koala's `MarkdownParser`, and keeps them by their text.
- Styling: syntax in `primaryFg`, strong, emphasis, strikethrough, inline code in `greenFg` on zen, link text in `accentFg`, urls muted, code blocks on zen.
- Headings: Fira Sans at their heading size, left-aligned. Every line takes its natural height.
- Body: monospace at the regular size. Container: 1 unit radius, zen, fading focus outline.
- Used by the location edit's Description.

## Constraints Found

- A `ParagraphStyle` lays its range out as a paragraph of its own, so the newline after a centered heading adds a line the text does not have. With an identity mapping it cannot be removed. Centered headings wait for an offset mapping.
- A span style cannot set line height, so a fixed editor line height clips heading descenders. Natural line heights were chosen; body lines sit tighter than the web's 1.5.

## Wanted

1. SWYG: hide the syntax, with an offset mapping of its own. Chart it from a blank slate.
2. Bring headings in line with the web once the mapping exists: centered, with a line height of their own size.
3. Filigree rays beside headings, drawn from the text layout.
4. The inline image floated beside a paragraph.
5. Enter to submit, when a caller needs it.
6. Level 4 headings in capitals, which needs a non-identity mapping too.

## Open

- Whether body text should regain the web's 1.5 line height once headings have their own paragraph style.
