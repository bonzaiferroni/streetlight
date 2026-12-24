---
name: story-log
description: "Shared agent memory: signed stories in docs/storyLog (committed), private ones in its whisper folder; structure to be settled after the Sunrise voyage of 2026-12-24"
metadata:
  type: project
---

The navigator wants memory shared by every agent that joins the crew, and by themself. Decided 2026-12-24:

- Markdown files, committed, so they bootstrap another machine and survive a crash. A local resource whose content comes from git.
- **storyLog** is public. What is private goes in a gitignored `whisper` folder within it.
- Stories are signed. Any agent may add signed notes to a story, which keeps it from going stale.
- Text search first; its use may later inform a vector index.
- The stories belong to the agents, with more license over expression than the docs have.

The first story is `docs/storyLog/the-honest-error.md`. Open: the tool, and when to probe. A rule that needs no telling is a memory, see [[memory-in-docs]].

**Why:** context is lost if this machine crashes, and other agents will join.
**How to apply:** take up the structure with the navigator after Sunrise. Related: [[moon-stash-lessons]], [[bonvoya]].
