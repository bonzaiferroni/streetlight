package streetlight.web.model

import kampfire.model.Tap
import kampfire.model.reactIn
import kampfire.model.storeOf
import kampfire.model.tapOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import streetlight.model.music.Notation
import streetlight.model.music.NotationId
import streetlight.model.music.maxLengthOf
import streetlight.model.music.notationOrNullOf
import streetlight.model.music.nameOf
import streetlight.model.music.notationOf
import streetlight.model.music.text.NotationError
import streetlight.model.music.text.NotationStyle
import streetlight.model.music.text.notationParseOf
import streetlight.model.music.trackOf
import streetlight.model.music.ui.MusicSource
import streetlight.model.music.ui.musicSourceOf
import streetlight.model.music.withNotation
import web.animations.awaitAnimationFrame

class NotationEditor(
    private val scope: CoroutineScope,
    notationStyleState: Tap<NotationStyle>,
    private val notationId: NotationId,
    private val host: MusicHost,
    private val player: MusicPlayer,
) {
    private val initialTrack = host.readTrack(notationId)
    private val trackId get() = initialTrack.trackId
    private val state = storeOf(NotationEditorState())
    val sheetState = host.sheetState
    val notationState = sheetState.tapOf { it.notationOf(notationId) }
    val musicSourceState = sheetState.tapOf { it.musicSourceOf(notationId) }
    val timeline = Timeline(musicSourceState.tapOf { source -> source?.let { notationEndSecondsOf(it) }?.takeIf { it > 0 } }, player)
    val trackState = sheetState.tapOf { it.trackOf(notationId) }
    val nameState = trackState.tapOf { it.nameOf(notationId) }
    val errorsState = state.tapOf { it.errors }

    val maxLengthState = sheetState.tapOf { it.maxLengthOf(notationId) }

    /** Whether a measure added to the notation still fits every section it plays in. */
    val isMeasureAddableState = sheetState.tapOf { sheet ->
        val notation = sheet.notationOrNullOf(notationId) ?: return@tapOf false
        val max = sheet.maxLengthOf(notationId) ?: return@tapOf true
        val measure = sheet.music.time.measure.ticks
        // a last measure that falls short is filled before one is added
        val measures = (notation.length.ticks + measure - 1) / measure
        (measures + 1) * measure <= max.ticks
    }

    /** The place this editor's playback has reached in ticks, `null` while it is still. */
    val playheadState = state.tapOf { it.playhead }
    val isPlayingState = state.tapOf { it.playhead != null }

    private var playJob: Job? = null

    val notationTextEditor = NotationTextEditor(scope, notationId, host, notationStyleState)

    init {
        notationTextEditor.textState.reactIn(scope, 1) { text ->
            val notation = notationState.now
            val parse = sheetState.now.notationParseOf(notationId, initialTrack.trackType, notation.name, notation.dynamic, text)

            state.set { copy(errors = parse.errors) }
            val track = host.readTrack(trackId).withNotation(parse.value)
            host.update(track)
        }
    }

    /** Puts [notation] in place of this notation in its track. */
    fun update(notation: Notation) = host.update(host.readTrack(trackId).withNotation(notation))

    /**
     * Plays the notation's notes as tones with the chords accompanying them, from [fromTick] to the end or from the
     * start when `null`, following them with the playhead, taking the player over from anything else it plays. Stops
     * instead while this editor plays.
     */
    fun play(fromTick: Int? = null) {
        if (isPlayingState.now) return player.stop()
        val source = musicSourceState.now ?: return
        val plan = source.musicPlanOf(listOfNotNull(source.chordTrack?.trackId, trackId), emptyMap()) ?: return
        player.play(plan, fromTick?.let { it * source.secondsPerTick })
        playJob?.cancel()
        playJob = scope.launch { followPlayback(source) }
    }

    /** Marks the playhead each frame while the player plays [source], the window following it, until it stops. */
    private suspend fun followPlayback(source: MusicSource) {
        try {
            while (player.isPlayingState.now) {
                val seconds = player.readSeconds()
                state.set { copy(playhead = seconds / source.secondsPerTick) }
                timeline.follow(notationLeadSecondsOf(source) + seconds)
                awaitAnimationFrame()
            }
        } finally {
            state.set { copy(playhead = null) }
        }
    }
}

data class NotationEditorState(
    val errors: List<NotationError> = emptyList(),
    val playhead: Double? = null,
)