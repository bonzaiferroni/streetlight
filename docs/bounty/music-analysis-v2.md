# Music Analysis V2

Notes for the next pass on the listen analysis, slated for a later session. Lab findings to date are in `music-analysis-lab.md`.

## Section Names

Name sections by their place in the song, then refine where a type proves to have distinct qualities in common.

- A short section at the start is likely an intro, and a short section at the end an outro.
- A longer section that follows the intro and repeats is likely a verse.
- After the verse, a short section that reliably comes before another distinct repeated section is likely a bridge, and the section it leads to a chorus.

## Section Bounds

A section tends to start too late, so the section before it takes its first measure.

## Audio Check

A first stage checks that the recording holds music before the rest runs. A wrong mic picked by the browser records only silence, and the analysis then bails out early with a message that no audio was heard.

The same stage finds where the music starts, since the user may begin playing a while after pressing record, and the analysis reads from there. `listenAnalysisOf` has no guard for either today: key, onsets, timbre and the rest read the whole recording, leading silence included.

A wrong mic or a quiet room still records some noise, so neither check can rest on silence alone. Both judge music by its volume and by other signs, such as a steady rhythm, and will take some refinement against real recordings.
