---
name: moon-voyage
description: "Overnight solo voyages (rules in docs/AGENTS.md); first one 2026-12-19 a success, merged; its bounties kept and waiting"
metadata:
  type: project
---

The first moon voyage sailed 2026-12-19 and was merged to main on 2026-12-20. The navigator called it a wild success and wants to develop the idea further. All its bounties (`docs/bounty/moon-*.md`) were kept, to be taken up in later sessions. Answers they left in bonvoya are read with `tools/bonvoya/moon.py replies`.

The second sailed 2026-12-20: it surveyed the launch. `docs/bounty/moon-launch-survey.md` and the planned bonvoya voyage `maiden-voyage` hold what the launch needs.

Its questions were answered 2026-12-21, and the decisions are in the bounties. The navigator found two unclear, as they used terms coined on the voyage: questions now name properties and functions from the code (Moon Questions in `docs/AGENTS.md`).

**Why:** it spends tokens that would go unused; the navigator reviews each item in the morning.
Since 2026-12-24 I may commit when the navigator asks for it, by name of the work at hand; otherwise the commits are theirs.

**How to apply:** before sailing, see that bonvoya answers on 8765 ([[dev-server-is-mine]]). Tokens are weighted input 1, output 5, cache read 0.1, cache write 2; about 3.7M weighted was 4% of a week. From the third voyage on, work is kept in named stashes (Moon Stash in `docs/AGENTS.md`, decided 2026-12-21), popped one at a time in the morning review. The navigator makes every commit; stashing then and popping in the review are my only git writes unless asked. Related: [[music-studio-resting]].
