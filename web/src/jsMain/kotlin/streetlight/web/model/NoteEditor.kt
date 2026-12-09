package streetlight.web.model

import kampfire.model.storeOf
import kampfire.model.tapOf

/**
 * The notes of a notation as an editor holds them: the one selected, by its position among the notes but not the
 * rests.
 */
class NoteEditor {
    private val state = storeOf(NoteEditorState())

    val selectedNotePositionState = state.tapOf { it.selectedNotePosition }

    /** Selects the note at [notePosition], or none for `null`. */
    fun select(notePosition: Int?) = state.set { copy(selectedNotePosition = notePosition) }
}

data class NoteEditorState(
    val selectedNotePosition: Int? = null,
)
