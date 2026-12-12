package streetlight.web.model

import kampfire.model.storeOf
import kampfire.model.tapOf
import streetlight.model.music.Beats

/** A [NoteEditor] for a melody, whose drag also moves the selected note to another key. */
class MelodyEditor : NoteEditor {
    private val state = storeOf(MelodyEditorState())

    override val selectedNotePositionState = state.tapOf { it.selectedNotePosition }
    override val shiftTicksState = state.tapOf { it.shiftTicks }
    override val stretchTicksState = state.tapOf { it.stretchTicks }
    val toneState = state.tapOf { it.tone }
    override val toolState = state.tapOf { it.tool }
    val placementState = state.tapOf { it.placement }
    override val addBeatsState = state.tapOf { it.addBeats }
    override val hoveredNotePositionState = state.tapOf { it.hoveredNotePosition }

    override fun select(notePosition: Int?) = state.set { copy(selectedNotePosition = notePosition) }

    override fun shift(ticks: Int) = state.set { copy(shiftTicks = ticks) }

    override fun stretch(ticks: Int) = state.set { copy(stretchTicks = ticks) }

    /** Shows the selected note at [midi], or at its own key for `null`. */
    fun pitch(midi: Int?) = state.set { copy(tone = midi) }

    override fun toggleTool(tool: NoteEditorTool) = state.set {
        copy(
            tool = if (this.tool == tool) null else tool,
            selectedNotePosition = null,
            placement = null,
            hoveredNotePosition = null,
        )
    }

    override fun hoverNote(notePosition: Int?) = state.set { copy(hoveredNotePosition = notePosition) }

    override fun setAddBeats(beats: Beats) = state.set { copy(addBeats = beats) }

    /** Shows where the AddNote tool would place a note, or nowhere for `null`. */
    fun place(placement: MelodyPlacement?) = state.set { copy(placement = placement) }

    override fun clearDrag() = state.set { copy(shiftTicks = 0, stretchTicks = 0, tone = null) }
}

data class MelodyEditorState(
    val selectedNotePosition: Int? = null,
    val shiftTicks: Int = 0,
    val stretchTicks: Int = 0,
    val tone: Int? = null,
    val tool: NoteEditorTool? = null,
    val placement: MelodyPlacement? = null,
    val addBeats: Beats? = null,
    val hoveredNotePosition: Int? = null,
)

/** A note the AddNote tool would place [tick] ticks from the phrase's first note, [beats] long, on [midi]. */
data class MelodyPlacement(val tick: Int, val beats: Beats, val midi: Int)
