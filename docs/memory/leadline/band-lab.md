---
name: band-lab
description: "AutoBand lab in tools/bandLab: causal band (drums, bass, keys, harmony) following a live performer; review page; findings in notes.md"
metadata:
  node_type: memory
  type: project
  originSessionId: 075c48a7-c3c6-4d67-b7a0-57e7b6ea4ed9
  modified: 2026-12-06T04:35:19.358Z
---

AutoBand (2026-12-05): live accompaniment that follows the performer. Lab in tools/bandLab (Python on data/listen/venv), takes in data/band/takes, review page tools/bandLab/review (serve repo root). Findings, interface notes and open questions in tools/bandLab/notes.md. Later: a button on musicStudioScreen to AutoBandRoute, then an item sweep into Kotlin.

**Why:** the navigator reviews the prototype by ear before any Kotlin; no echo handling yet (band output assumed absent from the mic).
**How to apply:** iterate in the lab until approved; every decision must stay causal (decided LATENCY before it sounds). Related: [[listen-lab]], [[web-lab]].
