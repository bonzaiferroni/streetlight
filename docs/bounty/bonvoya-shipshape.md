# Bonvoya Shipshape

A side quest for after the Sunrise voyage of 2026-12-24, agreed with the navigator that morning: tests for bonvoya's Python, then its two large files split by job. The behavior stays the same throughout.

## 1. Tests First

They guard the split, so they come before it. Each runs in a throwaway repository, with a nested `server`, and touches nothing of the real one.

- The sunrise flow: a stash and its pair are popped, a dirty tree is refused, `pop --done` files the bounty, `pop --toss` leaves it open, and `finish` resumes the voyage before.
- `sail` clears the focus of the voyage before and names the new one.
- Many writers of the log at once lose no line.
- The focus stack: a level replaces those as deep or deeper.
- `take_event` refuses an event about nothing on the focus.

## 2. The Python

`bonvoya.py`, about 1070 lines, becomes `store`, `voyages`, `focus`, `sunrise` and `serve`, with the commands on top. `moon.py` imports from it, and follows. Shared helpers replace the repeats:

- the voyage underway, found in about nine places
- the items of a voyage across its legs, about seven
- the bounty level of the focus, about five

`focus.js` is written by several commands and by `await`, each reading and then saving. `locked("focus")` belongs around each, as `add_to_log` has for the log.

## 3. The Page

`bonvoya.js`, about 1500 lines, splits along the sections it already marks. The page also opens from disk, where a browser refuses `import`, so the parts load as plain scripts in order unless we give that up.

## Left Alone

The CSS, the data format, and the page that redraws whole.
