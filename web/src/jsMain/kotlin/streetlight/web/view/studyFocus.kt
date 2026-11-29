package streetlight.web.view

import koala.SvgFile
import koala.component.IconStyle
import koala.dom.ViewScope
import koala.dom.component.*
import koala.dom.layout.flowBlock
import koala.dom.layout.itemsBlock
import koala.model.IconAction
import koala.modifier.*
import koala.page.Id
import streetlight.model.music.MusicStudy
import streetlight.model.music.Study
import streetlight.model.ui.MusicStudioIndexRoute
import streetlight.web.dom.layout.actionRow
import streetlight.web.dom.layout.actionSection
import streetlight.web.dom.layout.topSection
import streetlight.web.model.MusicConfig
import streetlight.web.model.MusicPlayer
import streetlight.web.model.NoteFeedback
import streetlight.web.model.isScored
import streetlight.web.model.getStudySession
import streetlight.web.model.StudySession
import streetlight.model.music.ClipId
import koala.external.resizeFlow
import kotlinx.html.js.canvas
import streetlight.model.music.ui.NoteValue
import kotlinx.css.pct
import kotlinx.css.px
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import web.html.HTMLCanvasElement
import web.html.HTMLElement
import streetlight.web.model.portal
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.uuid.Uuid

context(config: MusicConfig, player: MusicPlayer)
fun ViewScope.studyFocus(study: MusicStudy) {
    val session = app.getStudySession(contentScope, study, config)
    // playback left running when the study closes would keep sounding
    onDispose { player.stop() }
    val settingsId = Id(Uuid.random().toString())
    popover(settingsId) {
        column(Padding(2)) { musicConfigMenu() }
    }
    topSection(
        label = study.label,
        onBack = { portal.go(MusicStudioIndexRoute) },
        headingMod = studyLabelTransition(study.study),
        icon = IconAction(SvgFile.Gear.large, "Settings", config = { setPopoverTarget(settingsId, true) }) { },
    ) {
        studyControls(session)
        // session.source.tracks.firstOrNull()?.let { notationLines(session.source, it, modify(AlignSelfCenter, Width100Pct), session.soundingState) }
        studyTrace(session)
        studyFeedback(session)
        studyClips(session)
    }
}

context(config: MusicConfig)
private fun ViewScope.studyControls(session: StudySession) = row(modify(AlignSelfCenter, AlignItemsCenter)) {
    button(SvgFile.PlayerPlay.filled, { session.play() }, modify(IconStyle.DefaultMod, Attribute.AriaLabel.to("Play")))
    button(SvgFile.PlayerStop.filled, { session.stop() }, modify(IconStyle.DefaultMod, Attribute.AriaLabel.to("Stop")))
    button(SvgFile.PlayerRecord.filled, { session.record() }, modify(IconStyle.DefaultMod, Attribute.AriaLabel.to("Record")))
    switch("lyrics", config.isLyricsShownState)
    flowBlock(session.isCalibratedState) { isCalibrated ->
        if (!isCalibrated) flowBlock(session.isCalibratingState) { isCalibrating ->
            button(if (isCalibrating) "Calibrating" else "Calibrate", { session.calibrate() })
        }
    }
}

/**
 * Renders the pitch of the take recording, or the latest one, against the study's notes, scored once it ends, through
 * a window with the playhead [TRACE_NOW_SHARE] of the way in and [TRACE_AHEAD_MEASURES] ahead of it.
 */
private fun ViewScope.studyTrace(session: StudySession) {
    val source = session.source
    val track = source.tracks.firstOrNull() ?: return
    val startTick = source.measureTickOf(0)
    val rollTicks = (source.duration - startTick).toDouble()
    val pulseTicks = source.time.pulse.ticks.toDouble()
    val windowTicks = TRACE_AHEAD_MEASURES / (1 - TRACE_NOW_SHARE) * source.time.measure.ticks
    lateinit var rollElement: HTMLElement
    lateinit var canvasElement: HTMLCanvasElement
    lateinit var soundingElement: HTMLCanvasElement
    lateinit var wordsElement: HTMLCanvasElement
    val layerMod = modify(PositionAbsolute, Css.Top.of(0.px), Css.Left.of(0.px), Width100Pct, Height(64))
    lateinit var nowElement: HTMLElement
    // the roll as wide as it is long at the window's scale, its left edge at the playhead's place, slid by its playhead
    column(modify(PositionRelative, OverflowClip, Height(64), Width100Pct, ZenBg, BorderRadius1)) {
        // the playhead's place and an eighth after it, shown while recording, still as the roll slides over it
        nowElement = div(modify(
            PrimaryBg, OpacityLow, PositionAbsolute, Css.Top.of(0.px), Height(64), DisplayNone,
            Css.Left.of((TRACE_NOW_SHARE * 100).pct), Css.Width.of((NoteValue.Eighth.ticks / windowTicks * 100).pct),
        ))
        rollElement = div(modify(
            PrimaryFg, TextSmall, PositionAbsolute, Css.Left.of((TRACE_NOW_SHARE * 100).pct), Height(64),
            Css.Width.of((rollTicks / windowTicks * 100).pct),
        )) {
            // the notes hit and sounding under the roll, and the words over it
            soundingElement = canvas { addModifiers(Width100Pct, Height(64)) }.unsafeCast<HTMLCanvasElement>()
            canvasElement = canvas { addModifiers(layerMod) }.unsafeCast<HTMLCanvasElement>()
            wordsElement = canvas { addModifiers(layerMod) }.unsafeCast<HTMLCanvasElement>()
        }
    }
    launchEffect("studyTrace") {
        var drawnCount = 0
        combine(canvasElement.resizeFlow(), session.traceState.flow, session.traceClipIdState.flow) { _, trace, clipId ->
            val feedback = clipId?.let { session.feedbacks[it] }
            // a trace that only grew needs its new points, anything else the whole roll
            if (feedback == null && trace.size > drawnCount && drawnCount > 0) {
                canvasElement.drawPitchTrace(source, track, null, trace, drawnCount)
            } else {
                canvasElement.drawPitchRoll(source, track, feedback, trace)
            }
            drawnCount = trace.size
        }.collect()
    }
    launchEffect("studyTraceSounding") {
        combine(
            soundingElement.resizeFlow(),
            session.soundingState.flow,
            session.hitsState.flow,
            session.traceClipIdState.flow,
        ) { _, sounding, hits, clipId ->
            soundingElement.drawLiveNotes(source, track, clipId?.let { session.feedbacks[it] }, sounding, hits)
        }.collect()
    }
    launchEffect("studyTraceWords") {
        combine(wordsElement.resizeFlow(), session.traceClipIdState.flow) { _, clipId ->
            wordsElement.drawSyllables(source, track, clipId?.let { session.feedbacks[it] })
        }.collect()
    }
    launchEffect("studyTraceNow") {
        session.isRecordingState.flow.collect { isRecording ->
            if (isRecording) nowElement.unmodify(DisplayNone) else nowElement.modify(DisplayNone)
        }
    }
    launchEffect("studyTracePlayhead") {
        session.playheadState.flow.collect { playhead ->
            // while still, the window opens on the pickup
            val now = playhead ?: (startTick + windowTicks * TRACE_NOW_SHARE)
            rollElement.style.setProperty("translate", "${-(now - startTick) / rollTicks * 100}% 0")
            // a flash on each pulse that fades toward faint before the next
            if (playhead == null) {
                nowElement.style.removeProperty("opacity")
            } else {
                val fade = 1 - playhead.mod(pulseTicks) / pulseTicks
                nowElement.style.setProperty("opacity", "calc(var(--opacity-low) + (1 - var(--opacity-low)) * ${fade * fade})")
            }
        }
    }
}

/** Renders a summary of the feedback on the latest take. */
private fun ViewScope.studyFeedback(session: StudySession) {
    flowBlock(session.clipIdsState) { clipIds ->
        val feedback = clipIds.lastOrNull()?.let { session.feedbacks[it] } ?: return@flowBlock
        val scoredCount = session.source.tracks.firstOrNull()?.events?.count { it.isScored } ?: 0
        textBlock(feedbackSummaryOf(feedback, scoredCount, session.secondsPerTick), modify(TextAlignCenter, TextSmall))
    }
}

/** How many notes of [feedback] were sung, how far their pitch strayed and where they sat against the beat. */
private fun feedbackSummaryOf(feedback: List<NoteFeedback?>, scoredCount: Int, secondsPerTick: Double): String {
    val sung = feedback.filterNotNull()
    if (sung.isEmpty()) return "No notes heard in the last take."
    val pitch = sung.map { abs(it.pitch) }.median()
    val offsets = sung.map { it.time * secondsPerTick * 1000 }
    val offset = offsets.median()
    val spread = offsets.map { abs(it - offset) }.median()
    val side = if (offset < 0) "ahead of" else "behind"
    return "Sung ${sung.size} of $scoredCount notes · pitch off by ${pitch.roundToInt()} cents · " +
        "${abs(offset).roundToInt()} ms $side the beat, ± ${spread.roundToInt()} ms"
}

private fun List<Double>.median() = sorted()[size / 2]

private fun ViewScope.studyClips(session: StudySession) {
    actionSection(label = "Clips") {
        itemsBlock(session.clipIdsState, gapRems = null) { clipId ->
            val clip = session.clips[clipId] ?: return@itemsBlock
            column(ZenBg) {
                actionRow(
                    label = clip.name,
                    subtitle = clip.timing?.let { timing -> "timing $timing · pitch ${clip.pitch}" },
                    icons = listOf(
                        IconAction(SvgFile.PlayerPlay.small, "Play") { session.playClip(clipId) },
                        IconAction(SvgFile.Trash.small, "Remove") { session.removeClip(clipId) },
                    ),
                    background = null,
                )
                clipWave(session, clipId)
                clipPitch(session, clipId)
            }
        }
    }
}

/**
 * Renders the waveform of the take [clipId] across the width, from the pickup to the end like its pitch, once its
 * audio is read.
 */
private fun ViewScope.clipWave(session: StudySession, clipId: ClipId) {
    val clip = session.clips[clipId] ?: return
    val canvasElement = canvas { addModifiers(PrimaryFg, Height(24), Width100Pct) }.unsafeCast<HTMLCanvasElement>()
    launchEffect("clipWave") {
        val wave = session.readWave(clipId) ?: return@launchEffect
        fun frameOf(seconds: Double) = ((clip.leadSeconds + seconds) * wave.sampleRate).toInt()
        canvasElement.resizeFlow().collect {
            canvasElement.drawWave(wave, frameOf(session.startSeconds), frameOf(session.endSeconds))
        }
    }
}

/** Renders the pitch of the take [clipId] against the notes it was sung to, once its feedback is read. */
private fun ViewScope.clipPitch(session: StudySession, clipId: ClipId) {
    val track = session.source.tracks.firstOrNull() ?: return
    val canvasElement = canvas { addModifiers(PrimaryFg, Height(48), Width100Pct) }.unsafeCast<HTMLCanvasElement>()
    launchEffect("clipPitch") {
        val feedback = session.readFeedback(clipId) ?: return@launchEffect
        canvasElement.resizeFlow().collect { canvasElement.drawPitchRoll(session.source, track, feedback) }
    }
}

private const val TRACE_NOW_SHARE = 0.25
private const val TRACE_AHEAD_MEASURES = 4.0

fun studyLabelTransition(study: Study) = transition("study-${study.trackId}-${study.notationId ?: "track"}")
