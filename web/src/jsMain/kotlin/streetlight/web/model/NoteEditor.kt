package streetlight.web.model

import kampfire.model.storeOf
import kampfire.model.tapOf

/** The notes of a notation as an editor holds them: the one selected, by its index among the track's events. */
class NoteEditor {
    private val state = storeOf(NoteEditorState())

    val selectedIndexState = state.tapOf { it.selectedIndex }

    /** Selects the note at [index], or none for `null`. */
    fun select(index: Int?) = state.set { copy(selectedIndex = index) }
}

data class NoteEditorState(
    val selectedIndex: Int? = null,
)
