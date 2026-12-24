# Mic Ending

The general shape for how an `AudioMic` recording ends, so `Listener` and `ClipMic` can use the widget too. Tried in the mic lab, `tools/moonLab/mix`.

## Shape

Today `AudioMic.stop()` cancels `capture`, so a stopped recording is always lost. That suits a Mix session and nothing else. In the lab, `stop` asks instead, and `capture` decides what is kept:

```kotlin
private val capture: suspend (ending: Deferred<Unit>) -> Wave?
```

| Owner | Ends by itself | When stopped |
|---|---|---|
| A free recording, as `Listener` makes | Never | Keeps it all |
| A Mix session before its performance | No | Keeps nothing |
| A Mix session in its performance | At the end of the song | Keeps what was played |

Leaving the page still cancels the scope, which releases the mic.

The mic without a `capture` records until it is stopped, which is all `Listener` needs.

## What the lab showed

* Whole sessions run through the shape, in 9 tests.
* The phases need no change. Between the stop and the finished wave the mic is `Busy`, as it is now.
* Cutting the render at the stop matters: captures would otherwise carry on past the end of the playing.

## Settled

A Mix stopped in its performance keeps what was played, in place of the latest take (navigator, 2026-12-20). Mix is still rough, so its final shape may differ.
