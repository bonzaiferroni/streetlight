# Session End

A recording that ends by itself should end on the audio clock, not on the next drawn frame.

## What happens

`MixSession.capture`, `StudySession` and `ClipMic.record` each wait for their end in a loop on `awaitAnimationFrame()`. A browser draws no frames for a hidden tab or a locked phone, while the audio clock and the recorder carry on. The loop wakes only when the page is shown again, and the recording runs until then.

* A musician locks the phone or changes tabs in the performance and comes back ten minutes later: the take holds ten minutes of room after the song.
* `MixSession.renderWave` trims the start and not the end, so the rendered mix is as long.
* The take is in memory the whole time, at about 11 MB a minute for one channel at 48 kHz.

This is from reading the code and how browsers treat `requestAnimationFrame`. It has not been tried on a phone.

## Plan

1. A function shared by the three, which waits for a clock time and calls back on each frame that is drawn: wait on `delay` for the end, and draw in a child job. A hidden tab still wakes a timer, at worst about once a second, and less often when hidden for long.
2. Trim what was captured to the end the session asked for, so a late wake leaves no tail.

The second alone fixes the recording, whatever the timer does. I would do both.

## Question

1. Should the screen be kept awake while recording, with the Wake Lock API? Recommendation: yes, as a later item. A phone on a music stand will dim in the middle of a song.
