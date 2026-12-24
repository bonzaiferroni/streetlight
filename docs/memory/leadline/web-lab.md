---
name: web-lab
description: "tools/webLab holds plain HTML/JS UI prototypes; wizard lab + spec.md await the navigator's review before Kotlin (2026-12-05)"
metadata:
  node_type: memory
  type: project
  originSessionId: 10e4edef-49b2-493e-b15e-7711c060615a
  modified: 2026-12-05T23:40:53.635Z
---

`tools/webLab` prototypes web UI in plain HTML/JS before Kotlin; `lab.css` mirrors koala's theme and Presto rules, `shoot.mjs` catches view transition frames in Playwright, `sheet.py` tiles them. The wizard lab (`tools/webLab/wizard`) prototypes MusicWizard; `spec.md` there is the rigging proposal (flowBlock transition types, Presto Unfold/Launcher, Listener submodel shared with ListenEditor, MusicWizardRoute).

**Why:** the navigator wants to refine the prototype in the browser before any Kotlin is written.
**How to apply:** iterate in the lab until the navigator approves, then translate per spec.md; keep lab.css in step with koala. Related: [[listen-lab]].
