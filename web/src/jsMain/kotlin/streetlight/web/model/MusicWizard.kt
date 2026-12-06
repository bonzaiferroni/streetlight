package streetlight.web.model

import kampfire.model.Labeled
import kampfire.model.Messenger
import kampfire.model.storeOf
import kampfire.model.tapOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import streetlight.model.music.MusicId
import streetlight.model.music.MusicSheet
import streetlight.model.music.analysis.BeatGrid
import streetlight.model.music.analysis.ExpectedTracks
import streetlight.model.music.analysis.HeardTrackNames
import streetlight.model.music.analysis.heardMusicOf
import streetlight.model.music.freeTrackNameOf
import kotlin.math.roundToInt
import streetlight.model.studio.StudioDb
import streetlight.web.utility.BackgroundWorker

/**
 * Walks the user through making a music from a take of it, on the music of [initialSheet], or one yet to name when
 * `null`: its name, kept in [db], then the take its [listener] records and hears.
 */
class MusicWizard(
    private val scope: CoroutineScope,
    initialSheet: MusicSheet?,
    private val audio: StudioAudio,
    private val tones: TonePlayer,
    private val worker: BackgroundWorker,
    private val clipLibrary: ClipLibrary,
    private val db: StudioDb,
    private val messenger: Messenger,
) {
    private val state = storeOf(MusicWizardState(
        stage = if (initialSheet == null) MusicWizardStage.Name else MusicWizardStage.Listen,
        sheet = initialSheet,
    ))

    val stageState = state.tapOf { it.stage }

    /** The name of the music, or `null` before it is named. */
    val titleState = state.tapOf { it.sheet?.music?.name }

    /** The name the user gives the music. */
    val nameState = storeOf(initialSheet?.music?.name ?: "")

    /** The music being made, read once it is named. */
    val host by lazy {
        MusicHost(scope, state.now.sheet ?: error("The wizard's music is not yet named"), emptyList(), db)
    }

    /** The take of the music, recorded and heard. */
    val listener by lazy {
        Listener(scope, host, null, audio, tones, worker, clipLibrary, db, messenger).also { built ->
            scope.launch { built.phaseState.flow.collect { phase -> state.update { it.copy(isWorking = phase != ListenPhase.Idle) } } }
            scope.launch { built.listenClipState.flow.collect { clip -> state.update { it.copy(expected = clip?.expectedTracks) } } }
        }
    }

    /** The key guess the user picks, by its place among the guesses, the likeliest first. */
    val keyPickState = storeOf(0)

    /** The tempo guess the user picks, by its place among the guesses, the likeliest first. */
    val tempoPickState = storeOf(0)

    /** The section of the take the user looks at, by its place in the take. */
    val sectionPickState = storeOf(0)

    /** Whether the music is built with the chords heard. */
    val isAddChordsState = storeOf(true)

    /** Whether the music is built with the melody heard. */
    val isAddMelodyState = storeOf(true)

    /** Whether the music is built with the bass line heard. */
    val isAddBassState = storeOf(true)

    /** Whether the music is built with the drums heard. */
    val isAddDrumsState = storeOf(true)

    /** Whether the take is being recorded or heard, while the wizard holds its stage. */
    val isWorkingState = state.tapOf { it.isWorking }

    /** Whether the take was heard for the tracks the user expects of it now. */
    val isHeardAsExpectedState = state.tapOf { it.heardExpected != null && it.heardExpected == it.expected }

    fun setStage(stage: MusicWizardStage) = state.update { it.copy(stage = stage) }

    /** Hears the take for the tracks the user expects of it, and moves on to the review once it is heard. */
    fun hear() {
        val expected = listener.listenClipState.now?.expectedTracks
        val hearing = listener.analyze() ?: return
        scope.launch {
            hearing.join()
            if (listener.listenClipState.now?.analysis == null) return@launch
            state.update { it.copy(stage = MusicWizardStage.Review, heardExpected = expected) }
        }
    }

    /**
     * The beats of the tempo picked, to click along with the take: the grid the analysis tracked for the likeliest,
     * and for another, its beats laid evenly from the take's first beat. `null` before the take is heard.
     */
    fun clickGrid(): BeatGrid? {
        val analysis = listener.listenClipState.now?.analysis ?: return null
        val tracked = analysis.beatGrid ?: return null
        val pick = tempoPickState.now
        val tempo = analysis.tempoGuesses.getOrNull(pick)?.takeIf { pick > 0 } ?: return tracked
        val end = listener.takeState.now?.durationSeconds ?: tracked.beatSeconds.last()
        val first = tracked.beatSeconds.first()
        val beats = generateSequence(first) { it + 60.0 / tempo.bpm }.takeWhile { it < end }.toList()
        return BeatGrid(beats, tempo.time, downbeatPhase = 0)
    }

    /**
     * Builds the music from what the take was heard to hold: the key and tempo picked, the time heard with the tempo, the sections
     * and arrangement heard, and a track for each of the chords, melody, bass line and drums the user adds, kept in
     * [db] at once. Returns the music's id, or `null` before the take is heard.
     */
    suspend fun build(): MusicId? {
        val analysis = listener.listenClipState.now?.analysis ?: return null
        val musicNow = host.musicState.now
        val tempo = analysis.tempoGuesses.getOrNull(tempoPickState.now)
        val music = musicNow.copy(
            key = analysis.keyGuesses.getOrNull(keyPickState.now)?.key ?: musicNow.key,
            bpm = tempo?.bpm?.roundToInt() ?: musicNow.bpm,
            time = tempo?.time ?: musicNow.time,
        )
        val held = host.sheetState.now.tracks.mapTo(mutableSetOf()) { it.name }
        val names = HeardTrackNames(
            chords = freeTrackNameOf("Chords", held),
            melody = freeTrackNameOf("Melody", held),
            bass = freeTrackNameOf("Bass", held),
            drums = freeTrackNameOf("Drums", held),
        )
        val heard = heardMusicOf(music, analysis, names) ?: return null
        host.update(heard.music)
        heard.chordTrack?.takeIf { isAddChordsState.now }?.let { host.add(it) }
        heard.melodyTrack?.takeIf { isAddMelodyState.now }?.let { host.add(it) }
        heard.bassTrack?.takeIf { isAddBassState.now }?.let { host.add(it) }
        heard.drumTrack?.takeIf { isAddDrumsState.now }?.let { host.add(it) }
        // kept before the wizard closes, since its host closes with it
        db.music.saveMusicSheet(host.sheetState.now)
        return music.musicId
    }

    /**
     * Names the music for [nameState], creating it with its song the first time, and moves on to the take, returning
     * the music's id, or `null` while the name is blank.
     */
    suspend fun submitName(): MusicId? {
        val name = nameState.now.trim().takeIf { it.isNotEmpty() } ?: return null
        val sheet = state.now.sheet?.let { rename(it, name) }
            ?: db.music.readMusicSheet(db.createSongMusic(name).musicId)
            ?: return null
        state.update { it.copy(stage = MusicWizardStage.Listen, sheet = sheet) }
        return sheet.music.musicId
    }

    /** [sheet] with its music, and the song it plays, renamed [name]. */
    private suspend fun rename(sheet: MusicSheet, name: String): MusicSheet {
        val music = sheet.music.copy(name = name)
        host.update(music)
        db.song.flowSong(music.songId).first()?.let { db.song.saveSong(it.copy(title = name)) }
        return sheet.copy(music = music)
    }
}

/**
 * The [stage] of a [MusicWizard], on the music of [sheet] once it is named, whether its take [isWorking], the tracks
 * the user [expected] of the take, and those it was last heard for, [heardExpected].
 */
data class MusicWizardState(
    val stage: MusicWizardStage,
    val sheet: MusicSheet?,
    val isWorking: Boolean = false,
    val expected: ExpectedTracks? = null,
    val heardExpected: ExpectedTracks? = null,
)

enum class MusicWizardStage : Labeled {
    Name,
    Listen,
    Review;

    override val label get() = name
}
