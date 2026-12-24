# Count-in Latency

The mic measures its own delay in every session, from hearing the count-in. Calibrate may not be needed by anyone who plays through speakers.

## Why

A latency measured once does not hold. On the real take in `data/cancel/takes`, the sweep measured 144 ms and the recording right after it ran at 285 ms, as `tools/cancelLab/notes.md` already says. `MixSession` still uses the one saved by Calibrate, so a capture in that session would have played back 141 ms late, about a fifth of a beat at 90 bpm. With no calibration at all, it is late by the whole delay.

## Idea

Every Mix session starts with two measures of sticks. The app knows exactly when it played them, so finding them in the mic gives the delay, before the first capture begins:

1. When the first capture's window opens, take what the mic has heard since the count-in began.
2. Match it against the count-in as it was played, over delays up to half a second, each frequency counting alike (GCC-PHAT).
3. Correct the pedal with the result, and save it. When no peak stands out clearly, as with headphones, the latest one measured stands.

It runs in the mic lab, as `arrival_of` and `MixSession._latency_of_count`.

## What I measured

| Where | Result |
|---|---|
| The real take, a laptop's speakers and a USB mic | 285.1 ms. Each click seen on its own lands at 285.0 to 285.3. The peak stands 50 times over the rest, where 7 is enough |
| 1080 simulated rooms, with echoes, noise and someone noodling through the count | 728 found, each within a millisecond. 352 reported as not heard, all of them where the count was near or under the noise |
| 600 simulated rooms with headphones | Not heard, every time |

It was never wrong in any of them. The simulated rooms are simple, though, and there is only **one real take**, so this wants trying on a phone and over Bluetooth before it is trusted.

## Plan

1. Try it on a few more setups. `tools/cancelLab/gather.py` records takes ready for it.
2. Port `arrival_of` to Kotlin. `measureAcousticProfile` already does a matching job on the sweep.
3. `MixSession` measures each session, and `MixPedal` takes a new latency while it runs.
4. `StudySession` and `ClipMic` count in as well, and could follow.

## Settled

With the navigator, 2026-12-20. To be applied when the focus is on recording again.

* Every recording measures its delay from the count-in when it can, and saves it.
* When it cannot, for whatever reason, the last saved delay stands.

## Question

1. Where does Calibrate live? Recommendation: in the mic's gear menu, for someone who changes to headphones, and offered up front only when nothing was ever measured.
