# Wizard Rigging

The shape the lab proposes for a wizard in koala, shared by the music wizard, the scouts and the onboarders, and for `MusicWizard` in the music studio. It is written to be carried into Kotlin once the prototype settles.

## The Shape of a Wizard

A wizard is a run of stages shown one at a time in a frame. The frame has a head, a stage and a foot.

- **Head:** the subject's title, a close button, and the rail: a dot per stage on a line, the current one ringed by the marker, those passed checked and open to return to. The rail locks while the wizard works, as while it records or hears.
- **Stage:** one question, as a heading ("What's the song called?") with a line of hint under it, then what answers it.
- **Foot:** Back, from the second stage on, and the primary action. The primary action is always the next step, its label naming it: Next, Start listening, Stop, Hear it, Review, Build the song. It sticks to the bottom of the viewport while a long stage scrolls under it.

A wizard that has made its subject, as the music after its name, leaves it valid at every stage: closing it keeps what was made.

## Motion

Each transition says one thing. A pick of a value in place has none: the change shows at once.

| Change | What moves | What it says |
|---|---|---|
| Open | The frame grows out of the launcher, its content arriving once it has room | This came from what you pressed |
| Name given | The typed name rises from its field into the head | This is your song now |
| Stage forward or back | The marker glides first; the stage slides the way the wizard goes, inside the stage's box | Where you are, and which way you went |
| A phase within a stage | The mic becomes the stop, then the play button; the take's wave stays | The same take, in its next role |
| Heard | Each finding unfolds into its card; the wave carries over in its sections' colors | Here is what each line found |
| Build | The sections take their places in the arrangement one after another; the title travels to the music's head | The take became this |
| Close | The frame folds back into the button that opened it | Put away where it came from |

Live feedback runs outside transitions: the mic's ring follows the loudness, the wave grows as the take does, findings check off as they are heard, and a dot flashes on each beat while the take plays with clicks.

Reduced motion keeps the crossfades and drops the travel.

## Koala

### Stage Transitions

A change of stage runs as a view transition of type `wizard-forward` or `wizard-back`, by the order of the stages. `flowBlock` with `Transitioner` starts its transitions without types today, so it would take the types of each change, as `transitionTypes: (Value, Value) -> Set<String>`, or a wizard would start its own transitions as `transTabs` does. The types join `PrestoType` beside `TabsForward` and `TabsBackward`.

Under those types, the stage's snapshots slide by `3rem` and fade, the old out over 200ms and the new in over 320ms after 120ms, inside a stage box that clips them. A named element that enters or leaves with the stage, alone in its pair, slides with it.

### Proposed Presto Classes

- **Unfold:** a box that grows into another of a different kind, as a finding into its card. The group carries the box's fill and clips, both images keep their size at the top left, the old fades out over 140ms and the new fades in over 280ms after 180ms. `Presto.Expand` keeps both images opaque, the new over the old, which suits opaque fills; over the translucent card fills both show through.
- **Launcher:** what opens a wizard and what it folds back into, as the studio's add button and its popover, kept at its size at the center of the frame's box while the box grows or shrinks.

The frame itself is a `Presto.Card`: images at their size from the top left, so its head holds still while its height changes. Stretched to fill, the rail shows twice.

### Durations

The lab moves boxes over 360ms, the marker over 480ms, an unfold over 520ms and the sections of a build over 620ms, against Magic's 222ms. A box that travels far reads as a jump at 222ms. Whether a wizard's durations become Magic's slow interval or stay their own is open.

## Music Wizard

### Entry and Route

The new song popover gains Wizard beside New and Import. With a title typed, the music is created at once and the wizard opens at Listen; without one, it opens at Name. The name stage creates the music on Next, so the music is in the database before the listener comes to bear.

`MusicWizardRoute(musicId: MusicId?)` brings the focus `MusicStudioFocus.Wizard`, `null` before the music exists. A reload lands at Name without a music, and at Listen with one. Build routes to `MusicEditorRoute(musicId)`, which opens `musicFocus`.

### Models

`MusicWizard` holds the stage, the name, the picks of key and tempo, the tracks to add, and the build. Its `listener` is a submodel, `Listener`, which `ListenEditor` holds as well:

- **Listener:** the phase (idle, recording, saving, analyzing), the clip, the tracks expected of it, recording, playback with or without clicks, the analysis and its taps of guesses, grid, sections, chords, melody, bass and grooves.
- **ListenEditor:** keeps applying a guess at once, applying the whole analysis, and exporting.
- **MusicWizard:** applies the picks and the analysis on Build, adding only the tracks switched on.

The wizard's phases read from the listener: captured is idle with a clip, blocked is the mic's problem, heard is an analysis made for the tracks expected now. Back from Review to a take already heard offers Review again; a change to the tracks expected offers Hear it again.

### Hearing Progress

The findings check off one by one in the lab. The worker returns only its result today, so this asks `listenAnalysisTask` to report each finding as it is made. Without that, the list shows every line listening and checks them together.

### On the Horizon

A sailor may play parts in turn and combine them. Review would gain a way to add a take, each its own `Listener`, and the analysis would draw from them all.
