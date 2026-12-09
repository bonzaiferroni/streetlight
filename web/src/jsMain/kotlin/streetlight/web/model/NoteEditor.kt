package streetlight.web.model

import kampfire.model.storeOf
import kampfire.model.tapOf

/**
 * The notes of a notation as an editor holds them: the one selected, by its position among the notes but not the
 * rests, and how far a drag has moved it in ticks before the move is applied.
 */
class NoteEditor {
    private val state = storeOf(NoteEditorState())

    val selectedNotePositionState = state.tapOf { it.selectedNotePosition }
    val shiftTicksState = state.tapOf { it.shiftTicks }

    /** Selects the note at [notePosition], or none for `null`. */
    fun select(notePosition: Int?) = state.set { copy(selectedNotePosition = notePosition) }

    /** Shows the selected note moved [ticks] from where it stands. */
    fun shift(ticks: Int) = state.set { copy(shiftTicks = ticks) }

    fun clearShift() = shift(0)
}

data class NoteEditorState(
    val selectedNotePosition: Int? = null,
    val shiftTicks: Int = 0,
)
