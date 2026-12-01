package streetlight.web.view

import kampfire.model.tapOf
import koala.dom.ViewScope
import koala.dom.flowModifier
import koala.dom.component.div
import koala.dom.component.textBlock
import koala.modifier.*
import kotlinx.css.LinearDimension
import kotlinx.css.pct
import streetlight.model.music.TrackType
import streetlight.model.music.ui.ChordEvent
import streetlight.model.music.ui.DrumEvent
import streetlight.model.music.ui.MeasureLine
import streetlight.model.music.ui.MusicSource
import streetlight.model.music.ui.NotationEvent
import streetlight.model.music.ui.NoteEvent
import streetlight.model.music.ui.NoteValue
import streetlight.model.music.ui.TrackSource
import streetlight.model.music.ui.VocalEvent
import streetlight.model.music.ui.eventsOf
import streetlight.model.music.ui.onsetOf
import streetlight.model.music.ui.slursOf
import streetlight.model.music.ui.staffStepOf
import streetlight.web.model.MusicConfig
import web.html.HTMLElement

/**
 * Renders the measures of [line] of [track] in [source] as strips with [mod]: a staff when the track has one, then a
 * strip for its vocals, which [config] hides with the lyrics unless the track is vocals alone. Notes but drums can be
 * grabbed when [isGrabbable], and each note and syllable is handed to [onNote] by its index in the track's events.
 */
context(config: MusicConfig)
fun ViewScope.notationMeasures(
    source: MusicSource,
    track: TrackSource,
    line: MeasureLine,
    mod: Modifier? = null,
    isGrabbable: Boolean = false,
    onNote: ((Int, HTMLElement) -> Unit)? = null,
) {
    if (track.trackType == TrackType.Lyrics) return vocalStrips(source, track, line, mod, onNote)
    staffStrip(source, track, line, mod, isGrabbable, onNote)
    if (track.events.none { it is VocalEvent }) return
    div(null) { vocalStrips(source, track, line, mod, onNote) }
        .flowModifier(config.isLyricsShownState.tapOf { !it }, DisplayNone, contentScope)
}

/** The ticks of [line] from its first downbeat, which its measures share, a pickup hanging off its left. */
fun MusicSource.downbeatTicksOf(line: MeasureLine) =
    measureTickOf(line.measureEnd) - measureTickOf(maxOf(line.measureStart, 1))

/**
 * Renders the staff of [line] as a strip with [mod], crossed by each measure's bar, then its notes, each handed to
 * [onNote] as [notationMeasures] does.
 */
private fun ViewScope.staffStrip(
    source: MusicSource,
    track: TrackSource,
    line: MeasureLine,
    mod: Modifier?,
    isGrabbable: Boolean,
    onNote: ((Int, HTMLElement) -> Unit)?,
) {
    val window = track.layout.window
    div(modify(mod, MeasureStyle.Strip, Css.Height.of(stepsHeight(window.steps)))) {
        staff(source, track, line)
        for (index in line.measureStart until line.measureEnd) {
            div(source.measureMod(line, index)) {
                val eventStart = track.measures[index].eventStart
                track.eventsOf(index).forEachIndexed { i, event ->
                    val grabbable = MeasureStyle.Grabbable.takeIf { isGrabbable && event !is DrumEvent }
                    val element = note(event, source.onsetOf(event, index), window, source.key, grabbable)
                    if (element != null) onNote?.invoke(eventStart + i, element)
                }
            }
        }
        slurs(source, track, line)
    }
}

/**
 * Renders the slurs of [track] that cross [line] as arcs above their notes, from the onset of the first to that of the
 * last, each end above its note and the peak above every note it holds. A slur that crosses a line break is cut into a
 * piece open at the line's edge, that end above the nearest note on the line.
 */
private fun ViewScope.slurs(source: MusicSource, track: TrackSource, line: MeasureLine) {
    val window = track.layout.window
    val lineStart = source.measureTickOf(maxOf(line.measureStart, 1))
    val lineTicks = source.downbeatTicksOf(line).toDouble()
    val firstTick = source.measureTickOf(line.measureStart)
    val endTick = source.measureTickOf(line.measureEnd)
    for (slur in track.slursOf()) {
        val startTick = track.events[slur.start].tick
        val lastTick = track.events[slur.end].tick
        if (lastTick < firstTick || startTick >= endTick) continue
        val left = if (startTick >= firstTick) (startTick - lineStart) / lineTicks else 0.0
        val right = if (lastTick < endTick) (lastTick - lineStart) / lineTicks else 1.0
        // the units above the strip's bottom clearing each head the slur holds on this line
        val clearances = (slur.start..slur.end).map { track.events[it] }
            .filter { it.tick in firstTick until endTick }
            .mapNotNull { (it as? NoteEvent)?.midi }
            .map { STAFF_STEP_UNITS * window.stepOf(staffStepOf(it, source.key)) + SLUR_GAP_UNITS }
        if (clearances.isEmpty()) continue
        val start = clearances.first()
        val end = clearances.last()
        val peak = clearances.max() + SLUR_RISE_UNITS
        val bottom = minOf(start, end)
        fun units(count: Double) = "calc(var(--unit) * $count)"
        div(modify(
            MeasureStyle.Slur,
            Css.Left.of((left * 100).pct),
            Css.Width.of(((right - left) * 100).pct),
            Css.Bottom.of(LinearDimension(units(bottom))),
            Css.Height.of(LinearDimension(units(peak - bottom))),
            // each top corner reaching down to its own end
            Css.BorderRadius.of(LinearDimension("50% 50% 0 0 / ${units(peak - start)} ${units(peak - end)} 0 0")),
        ))
    }
}

/**
 * Renders the vocals of [line] as strips with [mod]: one for the song, or one for each section sung to a target, as its
 * verses would overlap. Each syllable is handed to [onNote] as [notationMeasures] does.
 */
private fun ViewScope.vocalStrips(
    source: MusicSource,
    track: TrackSource,
    line: MeasureLine,
    mod: Modifier?,
    onNote: ((Int, HTMLElement) -> Unit)?,
) {
    val vocals = track.events.filterIsInstance<VocalEvent>()
    val sectionIds = if (source.targetId == null) listOf(null) else vocals.map { it.sectionId }.distinct()
    sectionIds.forEach { sectionId ->
        div(modify(mod, MeasureStyle.Strip, Css.Height.of(stepsHeight(VOCAL_LINE_STEPS)))) {
            for (index in line.measureStart until line.measureEnd) {
                div(source.measureMod(line, index)) {
                    val eventStart = track.measures[index].eventStart
                    track.eventsOf(index).forEachIndexed { i, event ->
                        if (event !is VocalEvent || sectionId != null && event.sectionId != sectionId) return@forEachIndexed
                        val text = event.text ?: return@forEachIndexed
                        val share = event.beats.ticks.toDouble() / source.measureBeatsOf(index).ticks
                        val element = syllable(text, source.onsetOf(event, index), share)
                        onNote?.invoke(eventStart + i, element)
                    }
                }
            }
        }
    }
}

/**
 * Renders the staff of [line] a sixteenth ahead of its first downbeat, so each downbeat's note falls within its
 * measure, with a bar at each end. A bar between measures comes closer to its downbeat to stay halfway from a nearer
 * last note.
 */
private fun ViewScope.staff(source: MusicSource, track: TrackSource, line: MeasureLine) {
    val lineTicks = source.downbeatTicksOf(line).toDouble()
    val bottom = LinearDimension("calc(var(--unit) * ${STAFF_STEP_UNITS * track.layout.window.staffStep} - 1px)")
    val leadShare = NoteValue.Sixteenth.ticks / lineTicks
    val place = modify(Css.Left.of((-leadShare * 100).pct), Css.Right.of((leadShare * 100).pct), Css.Bottom.of(bottom))
    div(modify(MeasureStyle.Staff, place)) {
        bar(0.0)
        var end = 0.0
        for (index in maxOf(line.measureStart, 1) until line.measureEnd - 1) {
            val width = source.measureBeatsOf(index).ticks / lineTicks
            end += width
            val lastOnset = track.eventsOf(index).filter { it.isHead }.maxOfOrNull { source.onsetOf(it, index) } ?: 0.0
            bar(end + leadShare - minOf(leadShare, (1 - lastOnset) * width / 2))
        }
        bar(1.0)
    }
}

/** Whether this event draws a head on the staff, as a note, chord or drum that is not a rest. */
private val NotationEvent.isHead
    get() = when (this) {
        is NoteEvent -> midi != null
        is ChordEvent -> chord != null
        is DrumEvent -> hit != null
        is VocalEvent -> false
    }

/** The modifiers that place measure [index] across the strip of [line], a pickup hanging off its left. */
private fun MusicSource.measureMod(line: MeasureLine, index: Int) = modify(
    MeasureStyle.Measure,
    MeasureStyle.PickupMeasure.takeIf { index == 0 },
    Css.Width.of((measureBeatsOf(index).ticks.toDouble() / downbeatTicksOf(line) * 100).pct),
)

/** Renders a bar [share] of the way across its staff. */
private fun ViewScope.bar(share: Double) = div(modify(MeasureStyle.Bar, Css.Left.of((share * 100).pct)))

/**
 * Renders [text] [onset] across its measure, mid-strip, lined up with the left edge of a note's head there, cut off past
 * its [share] of the measure.
 */
private fun ViewScope.syllable(text: String, onset: Double, share: Double): HTMLElement {
    val place = modify(
        Css.Left.of((onset * 100).pct),
        Css.Bottom.of(stepsHeight(VOCAL_LINE_STEPS / 2)),
        Css.MaxWidth.of((share * 100).pct),
    )
    return textBlock(text, modify(MeasureStyle.Syllable, place))
}

/** The modifiers that draw a note of this value. */
val NoteValue.shapeMod
    get() = when (this) {
        NoteValue.Whole -> MeasureStyle.OpenNote
        NoteValue.Half -> modify(MeasureStyle.OpenNote, MeasureStyle.StemNote)
        NoteValue.Quarter -> MeasureStyle.StemNote
        NoteValue.Eighth -> MeasureStyle.OneFlagNote
        NoteValue.Sixteenth -> MeasureStyle.TwoFlagNote
    }

/** The height of [steps] staff steps, two to a staff space. */
fun stepsHeight(steps: Int) = LinearDimension("calc(var(--unit) * ${STAFF_STEP_UNITS * steps})")

/** The units between the middle of a slur's highest head and the slur. */
private const val SLUR_GAP_UNITS = 1.5

/** The units a slur's peak rises above the highest of its ends and notes. */
private const val SLUR_RISE_UNITS = 2.0

/** The staff steps a line of vocals takes. */
private const val VOCAL_LINE_STEPS = 4
