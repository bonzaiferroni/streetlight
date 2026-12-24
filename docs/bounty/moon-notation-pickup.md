# Notation Pickup

A certain gremlin: a melody or chord notation with a pickup often changes when it is written as text. Every note after the pickup moves, or the pickup grows.

## What happens

**What crosses the downbeat.** `MelodyParser`, `ChordParser` and `LyricParser` write as the pickup every note that *starts* before the downbeat, whole. When the last of them, a note or a rest, carries on past the downbeat, its whole length is read back as pickup, and the downbeat moves.

| | In 4/4 |
|---|---|
| Notation | A beat of rest is left after a one beat pickup note that starts on beat 3. The rest carries on into measure 1, whose first note is on beat 2 |
| Written | `5 0 0 \| 1 ...` |
| Read back | A pickup of three beats, and the note of beat 2 on beat 1 |

Rests beside each other are kept as one, so this is the usual case after an edit, not a rare one.

**Chords shorter than a pulse.** Each token of a chord pickup is a pulse long, so an eighth is read back as a quarter in 4/4, and as a dotted quarter in 6/8.

## How a streetlighter gets there

Place a note before the downbeat on the canvas of a melody or chord notation, then open it as text and change anything. Exporting the song as markdown and importing it does the same without opening the text. Reading text alone changes nothing, as `NotationTextEditor` saves only an edit. I found this from the code and the tests below, not in the browser.

## Proof

`assets/moon-notation-pickup/EditedNotationTest.kt` makes 2000 notations of each kind by the moves the canvas editors make, and reads each back from its text. It is ready to go in `model/src/commonTest/kotlin/streetlight/model/music/text`.

| Notation | Result today |
|---|---|
| Passage | All kept. `PolyParser` cuts what crosses the downbeat |
| Melody | Every failure has a pickup. No notation without one failed, in 4000 |
| Chords | The same |

## Fix

1. **Melody:** write the pickup as the end of a whole measure, with its leading rests left out. What crosses the downbeat then carries on after the bar line, as it does at every other: `5 0 | 0 1 ...`. The reader needs no change. I tried this on 4000 edited melodies and it kept every note.
2. **Lyrics:** the same writer. The reader gathers the pickup and the measures in two lists, so a `_` that opens the first measure is "a hold with no syllable before it". It needs one list, as `MelodyParser` has.
3. **Chords:** the same two lists, and the pulse, which waits on [chord-pickup](moon-chord-pickup.md).
4. **A pickup of a whole measure.** The melody and chord editors let a note start a full measure before the downbeat, and text reports that as "A pickup of a measure or more". `PolyTrack` stops a sixteenth short, through `earliestStartOf`. The others should as well.

## Also seen

`MelodyParser` writes a phrase whose last note is marked `Legato` as `2 - (`, which reads back with "A slur left open". An edit can leave one: remove the note a slur runs into, then the empty measure it was in.
