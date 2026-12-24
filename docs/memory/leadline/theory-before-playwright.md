---
name: theory-before-playwright
description: Diagnose from code only; Playwright/browser only when the navigator asks
metadata:
  node_type: memory
  type: feedback
  originSessionId: bc8c07ce-7abb-44ea-9e9f-b85a8a904bcc
  modified: 2026-10-18T16:43:58.277Z
---

Work UI/CSS issues from the code. Use Playwright or a browser only when the navigator asks. If the code shows no reason for the behavior, say so and ask what they see.

**Why:** Browser runs cost time and focus; the navigator plays the eyes. On 2026-10-18 I ran headless probes over a day-theme button "bug" that was just a subtle color change; the navigator said "it would be enough to say that the code doesn't show a reason."

**How to apply:** Read the styles, form a theory, propose the fix. When stumped, report "the code doesn't show a reason" and ask, rather than escalating to a browser on my own.

Exception (2026-12-23): a Moon Walk (docs/AGENTS.md) walks a UX path in a headless browser on a moon voyage by design; queue walks in the bonvoya `quests` voyage.
