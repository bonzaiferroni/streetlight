---
name: listen-lab
description: Python lab for Music Studio analysis; findings doc, data locations, captured clips
metadata:
  type: project
---

Python lab in tools/listenLab ports the shipped listen analysis and scores variants against GuitarSet and SALAMI. Findings and the ranked list for Music Studio live in docs/bounty/music-analysis-lab.md (written 2026-12-04). Data and venv live in data/listen (gitignored). Findings wait for a review with the navigator before any Kotlin changes. Real captures exported from the studio's Export button go in data/listen/captured; field.py and fieldviews.py run the chain on them, and the song charts in docs/songs are loose guides, not labels (navigator, 2026-12-05). Relates to [[chord-scoring-leads]].

Reference sets (navigator, 2026-12-07): a clip may come as a capture (`.ogx`, the target: tune for it) plus the official audio (`.m4a`, a source of truth for timing, start and sections), with a chart in docs/songs (`<song>.initial.md`, may drift). First: New Slang, `data/listen/captured/The Shins - New Slang.{m4a,ogx}` + `docs/songs/new-slang.initial.md`. Each clip gets a `<clip>.md` note beside it naming its references; intermediate label files for the tools are fine.

Workflow (2026-12-07): Waveform Profiles in data/listen/profiles (waveprofile.py, + .derived.npz caches), Music Profiles (musicprofile.py), dev set refs/dev.json (24 SALAMI) + every reference set per run (~1 min); full set only at milestones. References so far: new-slang (chart), bruises and pardon-me (navigator's ear marks, official clock).
