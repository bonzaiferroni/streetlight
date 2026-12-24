---
name: tests-sparse-no-runs
description: Don't run tests or compiles during work (even long bounties); only write a test when it clears real uncertainty
metadata:
  type: feedback
---

Don't run test suites as part of the flow, long bounties included. Don't compile either; the navigator compiles (2026-10-30), unless I have a specific reason. While working in bonvoya I do build, see [[dev-server-is-mine]]. Write a test on unstable code only when it genuinely clears up uncertainty. Unit tests only for what the compiler can't check.

Item sweeps with the navigator (bonvoya) carry no test cargo unless a test serves a compelling immediate purpose; tests get rigged on moon voyages instead (2026-12-22).

On a Sunrise voyage or any edit made together, don't test each fix in the browser either (2026-12-24): a rework of one stash ran long on repeated builds and headless checks. Make the edit, say what is unchecked, and queue the check in the `quests` voyage.

**Why:** the navigator (2026-10-16) said an earlier session "jumped the gun on tests"; tests stay sparse while code is unstable, to avoid the friction of tests that must change with it, and get brought in line once it settles.
**How to apply:** no compiles without a specific reason; skip `test`/`jvmTest` runs unless asked. docs/testing.md and AGENTS.md now say this.
