---
name: bonvoya
description: "tools/bonvoya: voyages chart + porthole as shared focus stack (bonvoya.py focus/await, since 2026-12-22); mark items as work settles"
metadata:
  node_type: memory
  type: project
  originSessionId: 1cda7715-db72-428a-b38c-5a4f24fb9e40
  modified: 2026-12-22T19:24:47.383Z
---

`tools/bonvoya` charts voyages; data in `logs/bonvoya` (gitignored).

Terms formalized 2026-12-22: a **voyage** is a session of work (navigator voyage or moon voyage); a **bounty** is a section of work, shaped as it helps by questions, cargo and sweep items. Navigator keeps "voyage" even where old multi-session charts (Maiden voyage) don't fit; "chart" was declined (it means data viz too).

The porthole is the shared workbench: a focus stack parlay › bounty › item › question (choice or wording roll), set with `bonvoya.py focus …`. The navigator answers from the page; I wait with `bonvoya.py await` run in the background (no tokens while waiting), act, set the next level, await again. Terminal talk continues alongside and outranks the page. Layouts: overview at `#`, voyage page = porthole over log, sidebar map + plan.

The terminal is freed for pure discussion: lists (cargo, impact, questions) go in the porthole, in containers with headings, keeping a./1. ids so they can be named in chat (2026-12-22). Link files to GitHub (`path#Lx-Ly`) and UI to the dev site with `[demo](/path)`.

When sweeping an item, `focus pop --done --summary … --demo … --commit … --delta … --call … --follow …` leaves its wake; always list the calls made where the shape was uncertain. On a "revisit" event, stage `focus review`, then `pop` after "All good" (2026-12-22).

After any UI change, put links to the changed pages in the porthole (asked 2026-12-21).

**Why:** the navigator wants one context with a singular focus, and ergonomic tooling so more tokens go to the work.
**How to apply:** when sailing with bonvoya, serve it (8765), run the dev server, put items/questions/rolls in the porthole and point to them in a short terminal line. Log bounties with `bonvoya.py log added <names>`; `done <item> "note"` as work settles. Don't leave separate lab servers running. Related: [[web-lab]], [[sweep-brief-done-summary]], [[moon-voyage]].

Refitted 2026-12-24: `bonvoya.py` and `moon.py` are command tables over `core/`, the page is `page/`, and `tests/` covers both. The README's "The Code" says how to add a command or a level. Run the tests after changing it; the server restarts itself.

Since 2026-12-24 (Sunrise voyage) the terminal is for questions and general discussion, and the full report lives in bonvoya alone: one report, not two. In chat, a stash or item gets a brief, freeform word, a single line being enough, with more only when it adds something. When a report needs a format bonvoya lacks, queue it as a moon quest.
