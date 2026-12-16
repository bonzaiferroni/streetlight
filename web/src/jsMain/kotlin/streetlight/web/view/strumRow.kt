package streetlight.web.view

import kampfire.model.Tap
import kampfire.model.combine
import koala.dom.ViewScope
import koala.dom.component.*
import koala.dom.layout.flowBlock
import koala.modifier.*
import streetlight.model.music.Progression
import streetlight.model.music.StrumStroke
import streetlight.model.music.TimeSignature
import streetlight.model.music.text.TimeSnap
import streetlight.model.music.withStroke
import streetlight.web.model.NotationEditor

/**
 * Renders a button for each slot of the strum the progression [editor] edits repeats each measure, marked where a pulse
 * starts, showing the stroke there. A press steps its slot from a ring through a stroke down to a stroke up. A
 * progression without a strum shows a measure of empty sixteenths.
 */
context(editor: NotationEditor)
internal fun ViewScope.strumRow() = flowBlock(
    editor.slotPulsesState,
    modify(StudioStyle.StrumRow, TextSmall),
) { slotPulses ->
    fun strokeAt(slot: Int) = (editor.notationState.now as? Progression)?.strum?.strokes?.getOrNull(slot)
    val slots = slotPulses.mapIndexed { slot, isPulse ->
        val slotMod = if (isPulse) modify(StudioStyle.StrumSlot, StudioStyle.PulseSlot) else modify(StudioStyle.StrumSlot)
        button({
            val progression = editor.notationState.now as? Progression ?: return@button
            editor.update(progression.withStroke(slot, strokeAt(slot).next(), slotPulses.size))
        }, slotMod)
    }
    fun display() = slots.forEachIndexed { slot, element ->
        val stroke = strokeAt(slot)
        element.textContent = when (stroke) {
            StrumStroke.Down -> "↓"
            StrumStroke.Up -> "↑"
            null -> ""
        }
        element.setAttribute("aria-pressed", (stroke != null).toString())
        element.setAttribute("aria-label", "Strum ${slot + 1} of ${slots.size}: ${stroke?.name ?: "Ring"}")
    }
    display()
    launchEffect("strumRow") { editor.notationState.flow.collect { display() } }
}

/** Whether a pulse starts at each slot of the strum this editor shows. */
private val NotationEditor.slotPulsesState: Tap<List<Boolean>>
    get() = notationState.combine(sheetState) { notation, sheet ->
        val time = sheet.music.time
        val slotCount = (notation as? Progression)?.strum?.strokes?.size ?: time.sixteenthCount
        List(slotCount) { slot -> slot * time.measure.ticks % (slotCount * time.pulse.ticks) == 0 }
    }

private val TimeSignature.sixteenthCount get() = measure.ticks / TimeSnap.Sixteenth.beats.ticks

/** The stroke a press puts in place of this one, `null` for a ring. */
private fun StrumStroke?.next() = when (this) {
    null -> StrumStroke.Down
    StrumStroke.Down -> StrumStroke.Up
    StrumStroke.Up -> null
}
