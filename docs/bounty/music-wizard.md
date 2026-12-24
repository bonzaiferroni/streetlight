# Music Wizard

Notes left from the item sweep that brought the wizard lab (`tools/webLab/wizard`) into the studio, for a later pass.

## Open

- **Space to listen:** the lab started and stopped the take with the space bar, hinted under the mic. Not yet in `listenStage`.
- **A reload restores the take:** at `wizard/<id>`, the wizard's `Listener` starts without a clip, so a reload loses the take. It could take the music's latest `ListenClip`.
- **A picked tempo re-heard:** a tempo pick sets the music's bpm and time, but the sections, chords and notes stay on the grid tracked at the top guess. Re-hearing the take with the grid tracked at the picked guess would make the pick whole. `listenEditor` shares this.
- **Choosing what the editor applies:** `ListenEditor.applyToMusic` carries a `td:` for a box per property and track the apply changes.
- **More takes:** the next version offers two buttons after a take, add a reference or add to the analysis, so a sailor can play parts in turn and combine them.
- **Record again in the editor:** `recordAgain` removes the clip it replaces. In the wizard that is the one take; in `listenEditor` it removes a reference clip, which may want a confirm.
- **The blocked mic:** `Listener` shows the problem in place through `micProblemState` and still toasts it, so the wizard says it twice.
- **Stopping while saving:** the stop button and the foot's Stop stay live while the take saves.

## Suggestions

- **The Build landing:** the sections travel into the overview. The title and the tracks were left out: the title holds the crossfade name it rises into the head with, and the music page cannot tell which track came from which finding but by name.
- **The section stagger:** the lab set each section's travel a beat after the last on Build. The ship's travel moves them together.
- **The scouts' titles:** each scout's card is titled "New location" or "New event" and never named; its title could follow the editor's name field.
- **Reduced motion:** `WizardCss` slides the stage under every preference. The lab kept the crossfade and dropped the travel for reduced motion.
- **The lab's spec:** `tools/webLab/wizard/spec.md` now describes code that exists. It can fold into the lab's `notes.md` or go.
- **Unfold for Expand:** `Presto.Unfold` may replace `Presto.Expand`, which shows both states through translucent fills, starting with `actionCard`.
