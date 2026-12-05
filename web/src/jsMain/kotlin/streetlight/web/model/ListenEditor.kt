@file:OptIn(ExperimentalCoroutinesApi::class)

package streetlight.web.model

import kampfire.model.Messenger
import kampfire.model.Problem
import kampfire.model.storeOf
import kampfire.model.tapOf
import kampfire.model.toDataOr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import streetlight.model.music.Clip
import streetlight.model.music.ClipId
import streetlight.model.music.ClipType
import streetlight.model.music.ListenClip
import streetlight.model.music.Music
import streetlight.model.music.analysis.KeyGuess
import streetlight.model.music.analysis.ListenAnalysis
import streetlight.model.music.analysis.TempoGuess
import streetlight.model.music.analysis.ClipSection
import streetlight.model.music.analysis.beatFeaturesOf
import streetlight.model.music.analysis.beatChordsOf
import streetlight.model.music.analysis.BASS_ONSET_HERTZ
import streetlight.model.music.analysis.HeardTrackNames
import streetlight.model.music.analysis.NoteReach
import streetlight.model.music.analysis.drumHitsOf
import streetlight.model.music.analysis.heardBassOf
import streetlight.model.music.analysis.heardGroovesOf
import streetlight.model.music.analysis.heardMusicOf
import streetlight.model.music.analysis.heardNotesOf
import streetlight.model.music.analysis.melodyLineOf
import streetlight.model.music.freeTrackNameOf
import streetlight.model.music.analysis.beatGridOf
import streetlight.model.music.analysis.clipSectionsOf
import streetlight.model.music.analysis.timbreOf
import streetlight.model.music.analysis.keyGuessesOf
import streetlight.model.music.analysis.noteActivationsOf
import streetlight.model.music.analysis.onsetCurveOf
import streetlight.model.music.analysis.recognizedChromaOf
import streetlight.model.music.analysis.soundingOn
import streetlight.model.music.analysis.soundsBelowGuitar
import streetlight.model.music.analysis.tempoGuessesOf
import streetlight.model.studio.StudioDb
import streetlight.web.utility.downloadFile
import kotlin.math.roundToInt
import kotlin.time.Clock

/**
 * Listens to the reference clip [clipId] of the music of [host], or records one when `null`: a free take with no
 * lead-in or click, kept in [clipLibrary] and bound in [db] to the music as a [ListenClip]. Its analysis, saved on the
 * [ListenClip], guesses its key, and its tempo and time, which apply to the music, and tracks its beats, which [tones]
 * can click along with it. A new recording becomes the clip.
 */
class ListenEditor(
    private val scope: CoroutineScope,
    private val host: MusicHost,
    clipId: ClipId?,
    private val audio: StudioAudio,
    private val tones: TonePlayer,
    private val clipLibrary: ClipLibrary,
    private val db: StudioDb,
    private val messenger: Messenger,
) {
    private val state = storeOf(ListenState(clipId = clipId))
    val phaseState = state.tapOf { it.phase }

    /** Every key weighed by the clip's analysis, most certain first, or none before one. */
    val keyGuessesState = state.tapOf { it.listenClip?.analysis?.keyGuesses.orEmpty() }

    /** Every tempo weighed by the clip's analysis, most certain first, or none before one. */
    val tempoGuessesState = state.tapOf { it.listenClip?.analysis?.tempoGuesses.orEmpty() }

    /** The beats of the clip at its likeliest tempo, or `null` before an analysis tracks them. */
    val beatGridState = state.tapOf { it.listenClip?.analysis?.beatGrid }

    /** The sections heard on the clip's beats, in order, or none before an analysis hears them. */
    val sectionsState = state.tapOf { it.listenClip?.analysis?.sections.orEmpty() }

    /** The chord heard on each of the clip's beats, or none before an analysis hears them. */
    val chordsState = state.tapOf { it.listenClip?.analysis?.chords.orEmpty() }

    /** The notes of the clip's leading voice, or none before an analysis hears them. */
    val melodyState = state.tapOf { it.listenClip?.analysis?.melody.orEmpty() }

    /** The notes of the clip's bass line, or none before an analysis hears them. */
    val bassState = state.tapOf { it.listenClip?.analysis?.bass.orEmpty() }

    /** The groove of the drums in each of the clip's sections, or none until they are heard. */
    val groovesState = state.tapOf { it.listenClip?.analysis?.grooves.orEmpty() }

    val isPlayingState = audio.player.isPlayingState

    init {
        scope.launch {
            state.flow.map { it.clipId }
                .distinctUntilChanged()
                .flatMapLatest { id -> id?.let { db.listenClip.flowListenClip(it) } ?: flowOf(null) }
                .collect { listenClip -> state.update { it.copy(listenClip = listenClip) } }
        }
    }

    /** Starts a recording, or stops the one under way and keeps it. */
    fun toggleRecording() {
        when (state.now.phase) {
            ListenPhase.Idle -> scope.launch { start() }
            ListenPhase.Recording -> scope.launch { stop() }
            ListenPhase.Saving, ListenPhase.Analyzing -> Unit
        }
    }

    /**
     * Plays the clip, clicking each beat of its grid when [withClicks], downbeats louder, or stops it while it plays.
     */
    fun togglePlayback(withClicks: Boolean = false) {
        if (isPlayingState.now) {
            tones.stop()
            return audio.player.stop()
        }
        play(fromSeconds = 0.0, withClicks)
    }

    /** Plays the clip from the start of [section], clicking its beats when [withClicks]. */
    fun play(section: ClipSection, withClicks: Boolean = false) {
        val grid = beatGridState.now ?: return
        play(grid.beatSeconds.getOrNull(section.startBeat) ?: return, withClicks)
    }

    /**
     * Analyzes the clip for its key, its tempo and time, its beats, its sections, their chords, its melody and its
     * bass line, and saves the analysis on it.
     */
    fun analyze() {
        if (state.now.phase != ListenPhase.Idle) return
        scope.launch {
            state.update { it.copy(phase = ListenPhase.Analyzing) }
            try {
                val listenClip = state.now.listenClip ?: return@launch messenger.deliver(ListenProblem.noClip)
                val wave = readWave() ?: return@launch
                val samples = wave.channels.first()
                val notes = noteActivationsOf(samples, wave.sampleRate)
                val keyGuesses = keyGuessesOf(recognizedChromaOf(notes))
                val curve = onsetCurveOf(samples, wave.sampleRate)
                val tempoGuesses = tempoGuessesOf(curve)
                val beatGrid = tempoGuesses.firstOrNull()?.let { beatGridOf(curve, notes, it) }
                val sections = beatGrid?.let { clipSectionsOf(it, beatFeaturesOf(it, notes, timbreOf(samples, wave.sampleRate))) }
                val key = keyGuesses.first().key
                val chords = beatGrid?.let { beatChordsOf(it, notes, sections.orEmpty(), key) }
                val plucks = onsetCurveOf(samples, wave.sampleRate, BASS_ONSET_HERTZ).onsetSeconds()
                val bassNotes = if (soundsBelowGuitar(samples, wave.sampleRate)) {
                    noteActivationsOf(samples, wave.sampleRate, NoteReach.Bass)
                } else notes
                val bass = beatGrid?.let { heardBassOf(it, bassNotes, chords.orEmpty(), plucks) }
                val melody = beatGrid?.let { grid ->
                    heardNotesOf(melodyLineOf(samples, wave.sampleRate, bass.orEmpty().soundingOn(grid)), grid)
                }
                val analysis = ListenAnalysis(
                    keyGuesses = keyGuesses,
                    tempoGuesses = tempoGuesses,
                    beatGrid = beatGrid,
                    sections = sections.orEmpty(),
                    chords = chords.orEmpty(),
                    melody = melody.orEmpty(),
                    bass = bass.orEmpty(),
                )
                db.listenClip.saveListenClip(listenClip.copy(analysis = analysis))
            } finally {
                state.update { it.copy(phase = ListenPhase.Idle) }
            }
        }
    }

    /** Hands the viewer the clip as its Ogg Opus file. */
    fun export() {
        scope.launch {
            val clipId = state.now.clipId ?: return@launch messenger.deliver(ListenProblem.noClip)
            val bytes = clipLibrary.readBytes(clipId) ?: return@launch messenger.deliver(ListenProblem.noAudio)
            val name = clipLibrary.readClip(clipId)?.name ?: clipId.toString()
            downloadFile(bytes, "$name.opus", OGG_TYPE)
        }
    }

    /** Hears the drums of the clip on its analyzed beats, a groove for each section, and saves them on the analysis. */
    fun hearDrums() {
        if (state.now.phase != ListenPhase.Idle) return
        scope.launch {
            state.update { it.copy(phase = ListenPhase.Analyzing) }
            try {
                val listenClip = state.now.listenClip ?: return@launch messenger.deliver(ListenProblem.noClip)
                val analysis = listenClip.analysis ?: return@launch messenger.deliver(ListenProblem.noAnalysis)
                val grid = analysis.beatGrid ?: return@launch messenger.deliver(ListenProblem.noAnalysis)
                val wave = readWave() ?: return@launch
                val hits = drumHitsOf(wave.channels.first(), wave.sampleRate)
                val grooves = heardGroovesOf(hits, grid, analysis.sections)
                db.listenClip.saveListenClip(listenClip.copy(analysis = analysis.copy(grooves = grooves)))
            } finally {
                state.update { it.copy(phase = ListenPhase.Idle) }
            }
        }
    }

    /** Hands the viewer the clip's analysis as a JSON file. */
    fun exportAnalysis() {
        scope.launch {
            val clipId = state.now.clipId ?: return@launch messenger.deliver(ListenProblem.noClip)
            val analysis = state.now.listenClip?.analysis ?: return@launch messenger.deliver(ListenProblem.noAnalysis)
            val name = clipLibrary.readClip(clipId)?.name ?: clipId.toString()
            downloadFile(Json.encodeToString(analysis).encodeToByteArray(), "$name.analysis.json", JSON_TYPE)
        }
    }

    /**
     * Replaces the music's sections and arrangement with those the clip's analysis heard, and adds a chord track
     * playing the chords heard in each, a melody track singing the melody heard in each, a bass track playing the bass
     * line heard in each, and a drum track playing the grooves heard in each, once the drums are heard.
     */
    fun applyToMusic() {
        scope.launch {
            val clipId = state.now.clipId ?: return@launch messenger.deliver(ListenProblem.noClip)
            val analysis = state.now.listenClip?.analysis ?: return@launch messenger.deliver(ListenProblem.noAnalysis)
            val clipName = clipLibrary.readClip(clipId)?.name ?: clipId.toString()
            val sheet = host.sheetState.now
            val held = sheet.tracks.mapTo(mutableSetOf()) { it.name }
            val names = HeardTrackNames(
                chords = freeTrackNameOf("Chords from $clipName", held),
                melody = freeTrackNameOf("Melody from $clipName", held),
                bass = freeTrackNameOf("Bass from $clipName", held),
                drums = freeTrackNameOf("Drums from $clipName", held),
            )
            val heard = heardMusicOf(sheet.music, analysis, names) ?: return@launch messenger.deliver(ListenProblem.noAnalysis)
            host.update(heard.music)
            host.add(heard.chordTrack)
            heard.melodyTrack?.let { host.add(it) }
            heard.bassTrack?.let { host.add(it) }
            heard.drumTrack?.let { host.add(it) }
            messenger.deliverSuccess("Applied $clipName")
        }
    }

    /** Sets the music's key to the one [guess] proposes. */
    fun apply(guess: KeyGuess) = host.update(host.musicState.now.copy(key = guess.key))

    /** Sets the music's tempo and time to those [guess] proposes. */
    fun apply(guess: TempoGuess) = host.update(host.musicState.now.copy(bpm = guess.bpm.roundToInt(), time = guess.time))

    /** Plays the clip from [fromSeconds], clicking each beat of its grid after it when [withClicks], downbeats louder. */
    private fun play(fromSeconds: Double, withClicks: Boolean) {
        tones.stop()
        scope.launch {
            val wave = readWave() ?: return@launch
            val startClock = audio.player.play(listOf(PlacedPcm(wave, 0.0)), fromSeconds)
            val grid = beatGridState.now?.takeIf { withClicks } ?: return@launch
            grid.beatSeconds.forEachIndexed { index, seconds ->
                if (seconds >= fromSeconds) tones.click(startClock + seconds - fromSeconds, grid.isDownbeat(index))
            }
        }
    }

    private suspend fun start() {
        try {
            audio.recorder.start()
        } catch (error: Throwable) {
            return messenger.deliver(ClipMicProblem.micFailed(error.message))
        }
        state.update { it.copy(phase = ListenPhase.Recording) }
    }

    private suspend fun stop() {
        state.update { it.copy(phase = ListenPhase.Saving) }
        try {
            val captured = audio.recorder.stop() ?: return
            val music = host.musicState.now
            val clip = Clip(
                clipId = ClipId.random(),
                name = nextName(music),
                bpm = music.bpm,
                time = music.time,
                soundingKey = music.key,
                bars = 0,
                leadSeconds = 0.0,
                type = ClipType.Listen,
            )
            clipLibrary.saveClip(clip, captured.pcm).toDataOr(messenger) { return }
            db.listenClip.saveListenClip(ListenClip(music.musicId, clip.clipId, Clock.System.now()))
            state.update { it.copy(clipId = clip.clipId) }
            messenger.deliverSuccess("Saved ${clip.name}")
        } finally {
            state.update { it.copy(phase = ListenPhase.Idle) }
        }
    }

    /** The audio of the clip, or `null` after telling the user why there is none. */
    private suspend fun readWave(): Wave? {
        val clipId = state.now.clipId ?: return null.also { messenger.deliver(ListenProblem.noClip) }
        return clipLibrary.readWave(clipId) ?: null.also { messenger.deliver(ListenProblem.noAudio) }
    }

    /** The name of [music] with the first number from 1 that no kept clip holds. */
    private suspend fun nextName(music: Music): String {
        val names = clipLibrary.readClips().mapTo(mutableSetOf()) { it.name }
        return generateSequence(1) { it + 1 }.map { "${music.name} listen $it" }.first { it !in names }
    }
}

/** The [phase] of a [ListenEditor], with its clip [clipId], `null` before one is recorded, bound as [listenClip]. */
data class ListenState(
    val phase: ListenPhase = ListenPhase.Idle,
    val clipId: ClipId? = null,
    val listenClip: ListenClip? = null,
)

enum class ListenPhase { Idle, Recording, Saving, Analyzing }

private const val JSON_TYPE = "application/json"

object ListenProblem {
    val noClip = Problem("Record a clip first")
    val noAudio = Problem("The clip's audio could not be read")
    val noAnalysis = Problem("Analyze the clip first")
}
