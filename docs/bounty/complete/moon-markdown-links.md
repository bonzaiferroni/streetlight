# Markdown Links

*In a stash, 2026-12-23: moon: Markdown links (all three, and the query with no path).*

Three small things in what a streetlighter writes, each seen by running the parser.

| Written | Today | Wanted |
|---|---|---|
| `[Journey](https://en.wikipedia.org/wiki/Journey_(band))` | The link stops at the first `)`, so it goes to a page that is not there, and a stray `)` follows it | The whole address |
| `2 * 3 * 4` | The stars vanish and the 3 leans | As written |
| `M*A*S*H` | `A` leans and loses its stars | As written, or left alone as a rare one |

Wikipedia puts parentheses in the address of most bands that share a name with something else, so the first is the one that matters here.

## Fix

1. `parseLink` and `parseInlineImage` in `MarkdownSpanParser`, and `parseBlockImage` in `MarkdownParser`, find the closing `)` by counting the ones opened inside the address. `MarkdownRegex.ImageBlock` has the same limit.
2. `parseEmphasis` opens only where a `*` is not followed by a space, and closes only where one does not follow a space, as CommonMark has it.

## Also seen

`isValidAbsoluteUrl` refuses an address with a query and no path, such as `https://example.com?ref=1`. From reading the pattern: `(/[^\s]*)?` needs a slash first. It is valid, and rare.
