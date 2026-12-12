package streetlight.web.model

import kampfire.model.Tap
import streetlight.model.music.Beats

/**
 * The notes of a notation as an editor holds them: the one selected, by its position among the notes but not the
 * rests, how far a drag has moved and stretched it in ticks before the change is applied, and the tool in hand, which
 * takes a press on the canvas from selection.
 */
sealed interface NoteEditor {
    val selectedNotePositionState: Tap<Int?>
    val shiftTicksState: Tap<Int>
    val stretchTicksState: Tap<Int>
    val toolState: Tap<NoteEditorTool?>

    /** How long a note the AddNote tool places is, a measure for `null`. */
    val addBeatsState: Tap<Beats?>
    val hoveredNotePositionState: Tap<Int?>

    /** Selects the note at [notePosition], or none for `null`. */
    fun select(notePosition: Int?)

    /** Shows the selected note moved [ticks] from where it stands. */
    fun shift(ticks: Int)

    /** Shows the selected note [ticks] longer than it is. */
    fun stretch(ticks: Int)

    /** Takes up [tool], clearing the selection, or puts it down while it is in hand. */
    fun toggleTool(tool: NoteEditorTool)

    /** Marks the note at [notePosition] as the one under the pointer, or none for `null`. */
    fun hoverNote(notePosition: Int?)

    /** Has the AddNote tool place notes [beats] long. */
    fun setAddBeats(beats: Beats)

    /** Clears what a drag shows, before or after its change is applied. */
    fun clearDrag()
}

/** A tool for the canvas, which a press uses in place of selection. */
enum class NoteEditorTool {
    /** Places a note at a rest. */
    AddNote,

    /** Removes a note. */
    RemoveNote,
}
