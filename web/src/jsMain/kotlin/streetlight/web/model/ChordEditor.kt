package streetlight.web.model

import kampfire.model.Tap
import kampfire.model.storeOf
import kampfire.model.tapOf
import streetlight.model.music.Beats
import streetlight.model.music.Chord
import streetlight.model.music.ChordQuality
import streetlight.model.music.Chroma
import streetlight.model.music.Progression
import streetlight.model.music.Seventh

/**
 * A [NoteEditor] for the progression in [progressionState], drawn in a lane for each chord, whose drag also moves the
 * selected note to another lane's chord.
 */
class ChordEditor(progressionState: Tap<Progression?>) : NoteEditor {
    private val state = storeOf(ChordEditorState(addedChords = progressionState.now.chords))

    override val selectedNotePositionState = state.tapOf { it.selectedNotePosition }
    override val shiftTicksState = state.tapOf { it.shiftTicks }
    override val stretchTicksState = state.tapOf { it.stretchTicks }
    val chordState = state.tapOf { it.chord }
    override val toolState = state.tapOf { it.tool }
    val placementState = state.tapOf { it.placement }
    override val addBeatsState = state.tapOf { it.addBeats }
    override val hoveredNotePositionState = state.tapOf { it.hoveredNotePosition }

    /** The chords the progression holds, whose lanes stay. */
    val usedChordsState = progressionState.tapOf { it.chords }

    /** The chord of each lane, lowest first, by root from the tonic. */
    val lanesState = state.tapOf { it.addedChords.sortedWith(laneOrder) }

    override fun select(notePosition: Int?) = state.set { copy(selectedNotePosition = notePosition) }

    override fun shift(ticks: Int) = state.set { copy(shiftTicks = ticks) }

    override fun stretch(ticks: Int) = state.set { copy(stretchTicks = ticks) }

    /** Shows the selected note holding [chord], or its own for `null`. */
    fun rechord(chord: Chord?) = state.set { copy(chord = chord) }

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
    fun place(placement: ChordPlacement?) = state.set { copy(placement = placement) }

    /** Adds a lane for [chord], or removes its lane unless the progression holds it. */
    fun toggleLane(chord: Chord) {
        if (chord in usedChordsState.now) return
        state.set { copy(addedChords = if (chord in addedChords) addedChords - chord else addedChords + chord) }
    }

    override fun clearDrag() = state.set { copy(shiftTicks = 0, stretchTicks = 0, chord = null) }
}

data class ChordEditorState(
    val selectedNotePosition: Int? = null,
    val shiftTicks: Int = 0,
    val stretchTicks: Int = 0,
    val chord: Chord? = null,
    val tool: NoteEditorTool? = null,
    val placement: ChordPlacement? = null,
    val addBeats: Beats? = null,
    val hoveredNotePosition: Int? = null,
    /** The chords with a lane, from the progression's own when the editor opens. */
    val addedChords: Set<Chord> = emptySet(),
)

/** A note the AddNote tool would place [tick] ticks from the progression's first note, [beats] long, holding [chord]. */
data class ChordPlacement(val tick: Int, val beats: Beats, val chord: Chord)

/** The chords the chord menu offers on [root], the plain chord first. */
fun menuChordsOf(root: Chroma) = listOf(
    chordOf(root, ChordQuality.Major),
    chordOf(root, ChordQuality.Minor),
    chordOf(root, ChordQuality.Major, Seventh.Minor),
    chordOf(root, ChordQuality.Major, Seventh.Major),
    chordOf(root, ChordQuality.Minor, Seventh.Minor),
    chordOf(root, ChordQuality.Sus4),
    chordOf(root, ChordQuality.Diminished),
)

private fun chordOf(root: Chroma, quality: ChordQuality, seventh: Seventh? = null) =
    Chord(root, quality, seventh, extension = null, alterations = emptySet(), additions = emptySet(), bass = null)

/** The chords this progression holds, none for `null`. */
private val Progression?.chords get() = this?.notes.orEmpty().mapNotNull { it.chord }.toSet()

// by root from the tonic, then as the menu offers them, any it does not offer last on their root
private val laneOrder = compareBy<Chord>({ it.root.value }, { chord ->
    menuChordsOf(chord.root).indexOf(chord).takeIf { it >= 0 } ?: Int.MAX_VALUE
})
