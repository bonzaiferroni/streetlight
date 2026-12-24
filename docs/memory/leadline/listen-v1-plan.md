---
name: listen-v1-plan
description: "Listen analysis build V1: lab phase done 2026-12-07, Kotlin port with the navigator next; docs/bounty/listen-v1.md holds plan and questions"
metadata:
  node_type: memory
  type: project
  originSessionId: 8e901161-c5e1-453f-8bc8-3f9083967cfe
  modified: 2026-12-08T01:16:45.362Z
---

Build v0 shipped 2026-12-07; V1 (`LISTEN_BUILD = 1`) lab work finished the same day. Results, the Kotlin plan and open questions are in `docs/bounty/listen-v1.md` (Lab Results, Kotlin Plan, Questions); numbers in `docs/bounty/music-analysis-lab.md`.

Decided by the navigator: lab only during the sandbox phase, then Kotlin together (2026-12-08 morning). `Music.capo` exists and notation is written as played with its capo set.

Lab outcomes: tempo gate (beat lag must repeat) fixes Bruises 139-in-3; ghost sections = edge-name runs joined + music end; Spleeter vocal ONNX (3.8 s) → Instrumental names, voice bounds, melody from stem; HTDemucs and Basic Pitch ruled out; Beat This open.

**How to apply:** start from the Kotlin Plan in listen-v1.md; ask the Questions there first. Relates to [[listen-lab]].
