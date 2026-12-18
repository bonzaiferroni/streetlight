package streetlight.web.model

import kampfire.model.Tap
import kampfire.model.storeOf
import kampfire.model.tapOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import streetlight.model.music.ui.MusicTarget
import streetlight.model.music.NotationId
import streetlight.model.music.TrackId
import streetlight.model.music.ui.MeasureLine
import streetlight.model.music.ui.MusicSource
import streetlight.model.music.ui.TrackSource
import streetlight.model.music.ui.measureLineOf
import streetlight.model.music.ui.musicSourceOf
import web.animations.awaitAnimationFrame

class LaneEditor(
    private val scope: CoroutineScope,
    private val host: MusicHost,
    private val waveShelf: WaveShelf,
    private val player: MusicPlayer,
) {
    private val state = storeOf(LaneEditorState())

    private val cursorStore = storeOf(0.0)

    private var playJob: Job? = null

    val sheetState = host.sheetState

    /** The music of every track, which the lanes are drawn from. */
    val sourceState = sheetState.tapOf { it.musicSourceOf(MusicTarget()) }

    val lanesState = sourceState.tapOf { lanesOf(it) }

    val endSecondsState: Tap<Double?> = sourceState.tapOf { endSecondsOf(it).takeIf { it > 0 } }

    val timeline = Timeline(endSecondsState, player, cursorStore)

    fun play() {
        playJob?.cancel()
        playJob = scope.launch {
            val sheet = sheetState.now
            val source = sourceState.now
            val endSeconds = endSecondsOf(source).takeIf { it > 0 } ?: return@launch
            if (cursorStore.now >= endSeconds) timeline.follow(0.0)
            val leadSeconds = leadSecondsOf(source)
            val lanes = state.now
            val playing = sheet.tracks.filter { track ->
                lanes.soloId?.let { it == track.trackId } ?: (track.trackId !in lanes.mutedTracks)
            }
            val musicWaves = waveShelf.musicWavesOf(sheet).filterKeys { it.trackId !in lanes.tonedTracks }
            val plan = source.musicPlanOf(playing.map { it.trackId }, musicWaves) ?: return@launch
            player.play(plan, fromSeconds = cursorStore.now - leadSeconds)

            while (true) {
                awaitAnimationFrame()
                if (!player.isPlayingState.now) break
                timeline.follow((leadSeconds + player.readSeconds()).coerceIn(0.0, endSeconds))
            }
        }
    }

    fun stop() {
        playJob?.cancel()
        player.stop()
    }
}

data class LaneEditorState(
    val tonedTracks: Set<TrackId> = emptySet(),
    val mutedTracks: Set<TrackId> = emptySet(),
    val soloId: TrackId? = null,
)

/**
 * The lane of [track], shown as [label] and [steps] of the staff tall, holding a [LaneSection] for each time it plays
 * a notation after a lead-in [leadSeconds] long.
 */
data class Lane(
    val trackId: TrackId,
    val label: String,
    val steps: Int,
    val leadSeconds: Double,
    val track: TrackSource,
    val sections: List<LaneSection>,
)

/**
 * A section of a lane: a time its track plays a notation shown as [label] across [line], [durationSeconds] long from
 * [startSeconds]. It [isRepeat] when the lane has already played the notation.
 */
data class LaneSection(
    val label: String,
    val line: MeasureLine,
    val startSeconds: Double,
    val durationSeconds: Double,
    val isRepeat: Boolean,
)

private const val LEAD_ROOM_SECONDS = 0.5

/** The end of [source]'s playback, after its lead-in. */
fun endSecondsOf(source: MusicSource) = leadSecondsOf(source) + source.duration * source.secondsPerTick

/** The lead-in before [source]'s first downbeat: its pickup, and room before it. */
fun leadSecondsOf(source: MusicSource) = source.pickup.ticks * source.secondsPerTick + LEAD_ROOM_SECONDS

/** The end of a notation editor's view of [source], after its lead-in. */
fun notationEndSecondsOf(source: MusicSource) = notationLeadSecondsOf(source) + source.duration * source.secondsPerTick

/**
 * The lead-in before [source]'s first downbeat in a notation editor: a measure, or its pickup if longer, so a pickup
 * may be placed there, and room before it.
 */
fun notationLeadSecondsOf(source: MusicSource) =
    maxOf(source.pickup.ticks, source.meter.measure.ticks) * source.secondsPerTick + LEAD_ROOM_SECONDS

private fun lanesOf(source: MusicSource): List<Lane> {
    val leadSeconds = leadSecondsOf(source)
    return source.tracks.map { track ->
        val played = mutableSetOf<NotationId>()
        val sections = track.notations.filter { !it.isArrangement }.map { span ->
            LaneSection(
                label = span.label,
                line = span.measureLineOf(source.meter.measure.ticks),
                startSeconds = leadSeconds + span.start * source.secondsPerTick,
                durationSeconds = span.ticks * source.secondsPerTick,
                isRepeat = !played.add(span.notationId),
            )
        }
        Lane(track.trackId, track.name, track.layout.window.steps, leadSeconds, track, sections)
    }
}
