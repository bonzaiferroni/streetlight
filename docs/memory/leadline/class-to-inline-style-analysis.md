---
name: class-to-inline-style-analysis
description: "When converting a class utility to an inline style, analyze the DOM structure and stylesheets for conflicting rules first"
metadata: 
  node_type: memory
  type: feedback
  originSessionId: e5b9e1b8-0712-41f0-86eb-8a97f6a657c4
  modified: 2026-09-21T17:13:32.618Z
---

When converting a class utility to an inline style, include a DOM structure and stylesheet analysis in the bounty.

**Why:** An inline style outranks id and class rules. `PositionRelative` sat harmlessly on `#app-overlay`, whose id rule set `position: fixed`. After conversion it won, and the helm bar dropped to the bottom of the page.

**How to apply:** Before converting, look for stylesheet rules that set the same property on elements carrying the modifier. Report conflicts and redundant modifiers in the bounty list.
