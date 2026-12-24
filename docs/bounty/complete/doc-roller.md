# Doc Roller

A tool in bonvoya for editing documentation together, in rerolls. It serves the READMEs and the text of the site alike, and much of Maiden voyage is text: the privacy policy, the pitches, the placeholders and the support documents.

It streamlines the process under Documentation Editing in `docs/readme-documents.md`, which worked so well by hand on "Deleting your account" on 2026-12-21.

## The Loop

1. The agent puts the section of focus on the page.
2. The navigator flags the parts that want a reroll.
3. Below the content is a list of the flags, each with room for a reason. The reason is optional.
4. The navigator presses Submit.
5. The agent rerolls the flagged parts, carries each ruling to the other parts it affects, and the page refreshes with the new content.
6. Repeat until it is documentation we are both proud of.

## At Hand

- The review desk of the Moon Log already renders markdown in the page (`markdown` and `inline` in `bonvoya.js`), and an open page picks up a change within a few seconds.
- `POST /replies` takes what the navigator writes, from the page itself only, and keeps it in a file that only the server writes. `moon.py replies` reads it.

## Shape

- A roll is a file in `logs/bonvoya`: the title, the source file, the content as markdown, and its version.
- A flag holds the text selected, the version it was made on, and the reason.
- After a reroll, the parts that changed are marked, and those changed without being flagged are marked differently, so the navigator sees what a ruling carried.
- The earlier versions are kept for the roll, to compare or go back.
- `bonvoya.py roll` puts a section up, reads the flags, and puts up the next version.

## Reefs

- The content of the site lives in Kotlin, as `AccountDeletionContent`, and may hold a template such as a route. The roll shows the markdown it produces, and the agent carries the final text back to the source.
- The page is not the site. A last read happens where the readers will read it.

## Settled

1. The agent learns of a Submit from `bonvoya.py await`, which it runs in the background.
2. A flag is made by selecting text. The touch-screen fallback, pressing a paragraph, is not built yet.
3. The source changes once, when the roll is settled.

Built 2026-12-22 as the `wording` level of the focus (`bonvoya.py focus roll`), described in the bonvoya README under The Focus.
