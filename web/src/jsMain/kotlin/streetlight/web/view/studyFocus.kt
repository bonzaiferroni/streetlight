package streetlight.web.view

import streetlight.web.dom.component.confirmPopover

import koala.SvgFile
import koala.component.IconStyle
import koala.dom.ViewScope
import koala.dom.component.*
import koala.dom.layout.flowBlock
import koala.dom.layout.itemsBlock
import koala.model.IconAction
import koala.modifier.*
import koala.page.Id
import streetlight.model.music.Clip
import streetlight.model.music.Drift
import streetlight.model.music.MusicStudy
import streetlight.model.music.RECENT_COUNT
import streetlight.model.music.Study
import streetlight.model.ui.MusicClipRoute
import streetlight.model.ui.MusicStudioIndexRoute
import streetlight.web.dom.layout.actionRow
import streetlight.web.dom.layout.actionSection
import streetlight.web.dom.layout.topSection
import streetlight.web.model.MusicConfig
import streetlight.web.model.MusicPlayer
import streetlight.web.model.getStudySession
import streetlight.web.model.StudySession
import streetlight.model.music.ClipId
import streetlight.model.music.labelText
import koala.external.resizeFlow
import kotlinx.html.js.canvas
import kotlinx.css.pct
import kotlinx.css.px
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import web.html.HTMLCanvasElement
import web.html.HTMLElement
import streetlight.web.model.portal
import kotlin.math.roundToInt
import kotlin.uuid.Uuid

context(config: MusicConfig, player: MusicPlayer)
fun ViewScope.studyFocus(study: MusicStudy, initialClips: List<Clip>) {
    val session = app.getStudySession(contentScope, study, initialClips, config)
    // playback left running when the study closes would keep sounding
    onDispose { player.stop() }
    val settingsId = Id(Uuid.random().toString())
    popover(settingsId) {
        column(Padding(2)) { musicConfigMenu() }
    }
    topSection(
        label = study.label,
        onBack = { portal.go(MusicStudioIndexRoute) },
        headingMod = travel(studyTravelKey(study.study)),
        icon = IconAction(SvgFile.Gear.large, "Settings", config = { setPopoverTarget(settingsId, true) }) { },
    ) {
        studyControls(session)
        // session.source.targetTrack?.let { notationLines(session.source, it, modify(AlignSelfCenter, Width100Pct), session.soundingState) }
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
 * Renders the study's notes, with the pitch of the latest take scored against them once it ends, under the timeline of
 * the session, through its window.
 */
private fun ViewScope.studyTrace(session: StudySession) {
    val source = session.source
    val track = source.targetTrack ?: return
    val timeline = session.timeline
    val rollSeconds = session.endSeconds - session.startSeconds
    lateinit var rollElement: HTMLElement
    lateinit var canvasElement: HTMLCanvasElement
    lateinit var soundingElement: HTMLCanvasElement
    lateinit var wordsElement: HTMLCanvasElement
    val layerMod = modify(PositionAbsolute, Css.Top.of(0.px), Css.Left.of(0.px), Width100Pct, Height(64))
    lateinit var nowElement: HTMLCanvasElement
    context(timeline) { timeline() }
    // the roll as wide as it is long at the window's scale, slid to the window's start
    column(modify(PositionRelative, OverflowClip, Height(64), Width100Pct, ZenBg, BorderRadius1)) {
        // the cursor's place across the window, which the roll slides under
        nowElement = canvas { addModifiers(PrimaryFg, layerMod) }.unsafeCast<HTMLCanvasElement>()
        rollElement = div(modify(PrimaryFg, TextSmall, PositionAbsolute, Height(64))) {
            // the notes hit and sounding under the roll, and the words over it
            soundingElement = canvas { addModifiers(Width100Pct, Height(64)) }.unsafeCast<HTMLCanvasElement>()
            canvasElement = canvas { addModifiers(layerMod) }.unsafeCast<HTMLCanvasElement>()
            wordsElement = canvas { addModifiers(layerMod) }.unsafeCast<HTMLCanvasElement>()
        }
    }
    launchEffect("studyTrace") {
        combine(canvasElement.resizeFlow(), session.traceClipIdState.flow) { _, clipId ->
            // the trace kept off the live view, drawn once a take is scored
            val feedback = clipId?.let { session.feedbacks[it] }
            canvasElement.drawPitchRoll(source, track, feedback, if (feedback == null) emptyList() else session.traceState.now)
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
            wordsElement.drawLabels(source, track, clipId?.let { session.feedbacks[it] })
        }.collect()
    }
    launchEffect("studyTraceNow") {
        combine(
            nowElement.resizeFlow(),
            session.playheadState.flow,
            session.isRecordingState.flow,
            session.traceClipIdState.flow,
            timeline.windowState.flow,
        ) { _, playhead, isRecording, clipId, window ->
            // the playhead's place across the window, which scrolls to hold it in place as it plays
            val ratio = playhead?.let { window.toRatio(it * session.secondsPerTick - session.startSeconds) } ?: 0.0
            nowElement.drawNow(source, track, clipId?.let { session.feedbacks[it] }, ratio, playhead, isRecording)
        }.collect()
    }
    launchEffect("studyTraceWindow") {
        timeline.windowState.flow.collect { window ->
            rollElement.setStyle(Css.Width.of((rollSeconds / window.spanSeconds * 100).pct))
            rollElement.style.setProperty("translate", "${-window.startSeconds / rollSeconds * 100}% 0")
        }
    }
}

/** Renders the drift of the live take, then of the study's recent takes. */
private fun ViewScope.studyFeedback(session: StudySession) {
    flowBlock(session.liveClipIdState) { clipId ->
        val text = clipId?.let { session.clips[it] }?.drift?.text ?: return@flowBlock
        textBlock("Last take: $text", modify(TextAlignCenter, TextSmall))
    }
    flowBlock(session.recentDriftState) { drift ->
        drift ?: return@flowBlock
        textBlock("Last $RECENT_COUNT takes: ${drift.text}", modify(TextAlignCenter, TextSmall))
    }
}

/** This drift as the singer reads it. */
val Drift.text get() = listOfNotNull(
    pitch?.let { "pitch off ${hundredthsOf(it)} semitones" },
    "timing off ${hundredthsOf(timing)} beats",
    "${(missed * 100).roundToInt()}% missed",
).joinToString(" · ")

private fun hundredthsOf(value: Double) = (value * 100).roundToInt() / 100.0

/** Renders the study's latest take as a faint row of its own, then the saved takes. */
private fun ViewScope.studyClips(session: StudySession) {
    actionSection(label = "Clips") {
        flowBlock(session.liveClipIdState) { clipId ->
            clipId?.let { clipRow(session, it, isLive = true) }
        }
        itemsBlock(session.clipIdsState, gapRems = null) { clipId -> clipRow(session, clipId) }
    }
}

/** Renders the take [clipId]: its name and actions, linked to its own view once saved, or faint with a save action when [isLive]. */
private fun ViewScope.clipRow(session: StudySession, clipId: ClipId, isLive: Boolean = false) {
    val clip = session.clips[clipId] ?: return
    column(modify(ZenBg, OpacityHigh.takeIf { isLive })) {
        val removeId = Id(Uuid.random().toString())
        confirmPopover(removeId, "Remove ${clip.labelText}?", "Remove") { session.removeClip(clipId) }
        actionRow(
            label = clip.labelText,
            route = MusicClipRoute(clipId).takeIf { !isLive },
            labelMod = travel(clipTravelKey(clipId)),
            subtitle = clip.drift?.text,
            icons = listOfNotNull(
                IconAction(SvgFile.DeviceFloppy.small, "Save") { session.saveLiveClip() }.takeIf { isLive },
                IconAction(SvgFile.PlayerPlay.small, "Play") { session.playClip(clipId) },
                IconAction(SvgFile.Trash.small, "Remove", config = { setPopoverTarget(removeId, true) }) { },
            ),
            background = null,
        )
        // clipWave(session, clipId)
        // clipPitch(session, clipId)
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
    val track = session.source.targetTrack ?: return
    val canvasElement = canvas { addModifiers(PrimaryFg, Height(48), Width100Pct) }.unsafeCast<HTMLCanvasElement>()
    launchEffect("clipPitch") {
        val feedback = session.readFeedback(clipId) ?: return@launchEffect
        canvasElement.resizeFlow().collect { canvasElement.drawPitchRoll(session.source, track, feedback) }
    }
}

/** The traveler key of the label of [study], shared by its rows and its heading. */
fun studyTravelKey(study: Study) = "study-${study.trackId}-${study.notationId ?: "track"}"
