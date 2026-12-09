package streetlight.web.model

import kampfire.model.storeOf
import kampfire.model.tapOf

/**
 * The notes of a notation as an editor holds them: the one selected, by its position among the notes but not the
 * rests, and how far a drag has moved and stretched it in ticks and the key it is drawn to, before the change is
 * applied.
 */
class NoteEditor {
    private val state = storeOf(NoteEditorState())

    val selectedNotePositionState = state.tapOf { it.selectedNotePosition }
    val shiftTicksState = state.tapOf { it.shiftTicks }
    val stretchTicksState = state.tapOf { it.stretchTicks }
    val toneState = state.tapOf { it.tone }

    /** Selects the note at [notePosition], or none for `null`. */
    fun select(notePosition: Int?) = state.set { copy(selectedNotePosition = notePosition) }

    /** Shows the selected note moved [ticks] from where it stands. */
    fun shift(ticks: Int) = state.set { copy(shiftTicks = ticks) }

    /** Shows the selected note [ticks] longer than it is. */
    fun stretch(ticks: Int) = state.set { copy(stretchTicks = ticks) }

    /** Shows the selected note at [midi], or at its own key for `null`. */
    fun pitch(midi: Int?) = state.set { copy(tone = midi) }

    fun clearDrag() = state.set { copy(shiftTicks = 0, stretchTicks = 0, tone = null) }
}

data class NoteEditorState(
    val selectedNotePosition: Int? = null,
    val shiftTicks: Int = 0,
    val stretchTicks: Int = 0,
    val tone: Int? = null,
)
