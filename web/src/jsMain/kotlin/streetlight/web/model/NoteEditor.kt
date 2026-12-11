package streetlight.web.model

import kampfire.model.storeOf
import kampfire.model.tapOf
import streetlight.model.music.Beats

/**
 * The notes of a notation as an editor holds them: the one selected, by its position among the notes but not the
 * rests, and how far a drag has moved and stretched it in ticks and the key it is drawn to, before the change is
 * applied, and the tool in hand, which takes a press on the canvas from selection, with where it would place a note.
 */
class NoteEditor {
    private val state = storeOf(NoteEditorState())

    val selectedNotePositionState = state.tapOf { it.selectedNotePosition }
    val shiftTicksState = state.tapOf { it.shiftTicks }
    val stretchTicksState = state.tapOf { it.stretchTicks }
    val toneState = state.tapOf { it.tone }
    val toolState = state.tapOf { it.tool }
    val placementState = state.tapOf { it.placement }
    val addBeatsState = state.tapOf { it.addBeats }
    val hoveredNotePositionState = state.tapOf { it.hoveredNotePosition }

    /** Selects the note at [notePosition], or none for `null`. */
    fun select(notePosition: Int?) = state.set { copy(selectedNotePosition = notePosition) }

    /** Shows the selected note moved [ticks] from where it stands. */
    fun shift(ticks: Int) = state.set { copy(shiftTicks = ticks) }

    /** Shows the selected note [ticks] longer than it is. */
    fun stretch(ticks: Int) = state.set { copy(stretchTicks = ticks) }

    /** Shows the selected note at [midi], or at its own key for `null`. */
    fun pitch(midi: Int?) = state.set { copy(tone = midi) }

    /** Takes up [tool], clearing the selection, or puts it down while it is in hand. */
    fun toggleTool(tool: NoteEditorTool) = state.set {
        copy(
            tool = if (this.tool == tool) null else tool,
            selectedNotePosition = null,
            placement = null,
            hoveredNotePosition = null,
        )
    }

    /** Marks the note at [notePosition] as the one under the pointer, or none for `null`. */
    fun hoverNote(notePosition: Int?) = state.set { copy(hoveredNotePosition = notePosition) }

    /** Has the AddNote tool place notes [beats] long. */
    fun setAddBeats(beats: Beats) = state.set { copy(addBeats = beats) }

    /** Shows where the AddNote tool would place a note, or nowhere for `null`. */
    fun place(placement: NotePlacement?) = state.set { copy(placement = placement) }

    fun clearDrag() = state.set { copy(shiftTicks = 0, stretchTicks = 0, tone = null) }
}

data class NoteEditorState(
    val selectedNotePosition: Int? = null,
    val shiftTicks: Int = 0,
    val stretchTicks: Int = 0,
    val tone: Int? = null,
    val tool: NoteEditorTool? = null,
    val placement: NotePlacement? = null,
    /** How long a note the AddNote tool places is, a measure for `null`. */
    val addBeats: Beats? = null,
    val hoveredNotePosition: Int? = null,
)

/** A note the AddNote tool would place [tick] ticks from the phrase's first note, [beats] long, on [midi]. */
data class NotePlacement(val tick: Int, val beats: Beats, val midi: Int)

/** A tool for the canvas, which a press uses in place of selection. */
enum class NoteEditorTool {
    /** Places a note at a rest. */
    AddNote,

    /** Removes a note. */
    RemoveNote,
}
