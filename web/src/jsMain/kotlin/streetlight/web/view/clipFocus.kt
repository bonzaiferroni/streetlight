package streetlight.web.view

import koala.dom.ViewScope
import koala.dom.component.*
import koala.external.resizeFlow
import koala.modifier.*
import kotlinx.html.js.canvas
import streetlight.model.music.Clip
import streetlight.model.music.ClipId
import streetlight.model.music.MusicSheet
import streetlight.model.music.labelText
import streetlight.model.ui.MusicStudioIndexRoute
import streetlight.model.ui.MusicStudyRoute
import streetlight.web.dom.layout.topSection
import streetlight.web.model.ClipEditor
import streetlight.web.model.getClipEditor
import streetlight.web.model.portal
import web.html.HTMLCanvasElement

/** Renders the take [clip], sung to the music of [sheet], under its name: its drift, its waveform, then its pitch. */
fun ViewScope.clipFocus(clip: Clip, sheet: MusicSheet) {
    val model = app.getClipEditor(clip, sheet)
    context(model) {
        topSection(
            label = clip.labelText,
            headingMod = travel(clipTravelKey(clip.clipId)),
            onBack = { portal.go(clip.trackId?.let { MusicStudyRoute(it, clip.notationId) } ?: MusicStudioIndexRoute) },
        ) {
            clip.drift?.let { textBlock(it.text, modify(TextAlignCenter, TextSmall)) }
            clipWave()
            clipPitch()
        }
    }
}

/** Renders the waveform of the take across the width, from the pickup to the end like its pitch, once its audio is read. */
context(model: ClipEditor)
private fun ViewScope.clipWave() {
    val canvasElement = canvas { addModifiers(PrimaryFg, ZenBg, Height(24), Width100Pct) }.unsafeCast<HTMLCanvasElement>()
    launchEffect("clipWave") {
        val wave = model.readWave() ?: return@launchEffect
        fun frameOf(seconds: Double) = ((model.clip.leadSeconds + seconds) * wave.sampleRate).toInt()
        canvasElement.resizeFlow().collect {
            canvasElement.drawWave(wave, frameOf(model.startSeconds), frameOf(model.endSeconds))
        }
    }
}

/** Renders the pitch of the take against the notes it was sung to, or the notes alone when it has no feedback. */
context(model: ClipEditor)
private fun ViewScope.clipPitch() {
    val track = model.source.targetTrack ?: return
    val canvasElement = canvas { addModifiers(PrimaryFg, ZenBg, Height(48), Width100Pct) }.unsafeCast<HTMLCanvasElement>()
    launchEffect("clipPitch") {
        val feedback = model.readFeedback()
        canvasElement.resizeFlow().collect { canvasElement.drawPitchRoll(model.source, track, feedback) }
    }
}

/** The traveler key of the name of the clip [clipId], shared by its row and its heading. */
fun clipTravelKey(clipId: ClipId) = "clip-$clipId"
