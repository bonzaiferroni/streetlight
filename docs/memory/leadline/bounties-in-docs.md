---
name: bounties-in-docs
description: Bounties live committed in docs/bounty by voyage folder; whisper/ is gitignored for security issues; finished bounties are deleted
metadata:
  type: project
---

Since 2026-12-24 bounties are committed in `docs/bounty`, a folder per voyage (`maiden-voyage`, `post-deploy`), loose ones at its root. A `whisper` folder, wherever one is useful, is gitignored. Finished bounties are deleted; git keeps them.

**Why:** a crash would have lost them, and Streetlight is public by design. The navigator whispers only for a security benefit, never for its own sake.
**How to apply:** whisper an open hole, or one fixed in source but not yet in production; no personal details in a public bounty. Whether to write one at all: [[no-bounty-doc-by-default]].
