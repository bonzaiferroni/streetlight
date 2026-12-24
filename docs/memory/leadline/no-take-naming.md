---
name: no-take-naming
description: "Don't name things \"take\" or \"hear/hearing\"; name the thing itself (wave, recording) or the process (analyze). \"Heard\" stays for hypothesized aspects"
metadata:
  node_type: memory
  type: feedback
  originSessionId: 810079d3-f781-4921-8ecc-7610850e4594
  modified: 2026-12-06T19:07:04.439Z
---

Avoid "take" in names and chat when proposing types, states or functions; it isn't descriptive. Name what the thing is: the audio is a wave, the stored record a clip, the state a ListenPhase.

**Why:** navigator, 2026-12-06, during the Listener sweep: "I wish you'd stop reaching for the word Take ... It is not very descriptive."

**How to apply:** when coining or carrying a name in the listen/record code, pick the concrete noun. Existing "take" names in code are candidates to rename as they come up, raised as questions. See [[naming-reuse-plain-terms]].

Same for "hear"/"hearing" as a process: the process is analysis (`analyze()`, `isAnalyzingState`). "Heard" earns its place when it names a hypothesized aspect of the music, what we believe was heard: `HeardChord`, `heardText`, `heardKey`, `HeardCardStyle`.

**Why:** navigator, 2026-12-07, ListenWizard cleanup: "the bulk of the issue was using \"hear\" instead of \"analyze\". When it stands for a hypothesized aspect of the music, it earns a place."
