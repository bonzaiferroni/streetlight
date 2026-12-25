package koala.dom.layout

import kampfire.model.Labeled
import kampfire.model.Tap
import kampfire.model.UIMessage
import koala.SvgFile
import koala.dom.View
import koala.dom.ViewScope
import koala.dom.component.button
import koala.dom.component.column
import koala.dom.component.icon
import koala.dom.component.row
import koala.dom.launchEffect
import koala.dom.mountChildView
import koala.dom.viewTransition
import koala.layout.WizardStyle
import koala.model.MenuAction
import koala.modifier.*
import koala.dom.component.heading
import koala.dom.component.textBlock
import koala.model.HeadingLevel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.html.span
import web.html.HTMLDivElement
import web.html.HTMLElement
import kotlin.enums.enumEntries

/**
 * Renders a wizard for the stage in [stage], one of the entries of the enum [Stage], in a card: a head with the
 * [title], or [untitled] while it is `null`, a close button calling [onClose] when given, a rail of the stages, and
 * the content [block] builds for the stage, which ends with a [wizardFoot].
 *
 * A change of stage runs as a view transition, the stage sliding the way the wizard goes. A passed stage on the rail
 * returns to it through [onStage], unless [isLocked] holds. [isRailStage] leaves a stage off the rail. A wizard's
 * names are fixed, so a page holds one.
 */
inline fun <reified Stage> ViewScope.wizardCard(
    stage: Tap<Stage>,
    title: Tap<String?>,
    untitled: String,
    noinline onStage: (Stage) -> Unit,
    noinline onClose: (() -> Unit)? = null,
    isLocked: Tap<Boolean>? = null,
    noinline isRailStage: (Stage) -> Boolean = { true },
    mod: Modifier? = null,
    noinline block: ViewScope.(Stage) -> Unit,
): HTMLDivElement where Stage : Enum<Stage>, Stage : Labeled =
    wizardCardOf(enumEntries<Stage>(), stage, title, untitled, onStage, onClose, isLocked, isRailStage, mod, block)

@PublishedApi
internal fun <Stage> ViewScope.wizardCardOf(
    stages: List<Stage>,
    stage: Tap<Stage>,
    title: Tap<String?>,
    untitled: String,
    onStage: (Stage) -> Unit,
    onClose: (() -> Unit)?,
    isLocked: Tap<Boolean>?,
    isRailStage: (Stage) -> Boolean,
    mod: Modifier?,
    block: ViewScope.(Stage) -> Unit,
): HTMLDivElement where Stage : Enum<Stage>, Stage : Labeled {
    lateinit var titleElement: HTMLElement
    lateinit var rail: HTMLDivElement
    lateinit var stageMount: HTMLDivElement
    val card = column(modify(WizardStyle.Card, mod)) {
        row(WizardStyle.Head) {
            titleElement = textBlock(mod = WizardStyle.Title)
            onClose?.let { button(SvgFile.X.small, "Close", it) }
        }
        rail = row(WizardStyle.Rail) { }
        stageMount = column(WizardStyle.Stage)
    }
    var railView: View? = null
    var stageView: View? = null
    var shown = stage.now

    fun drawTitle(text: String?) {
        titleElement.textContent = text ?: untitled
        if (text == null) titleElement.modify(WizardStyle.Untitled) else titleElement.unmodify(WizardStyle.Untitled)
    }

    fun drawRail(current: Stage, isRailLocked: Boolean) {
        railView?.dispose()
        railView = mountChildView("wizardRail", rail) {
            stages.filter(isRailStage).forEachIndexed { index, railStage ->
                val isDone = railStage.ordinal < current.ordinal
                val isCurrent = railStage == current
                val isOpen = isDone && !isRailLocked
                column(modify(WizardStyle.Step, WizardStyle.StepDone.takeIf { isDone }, WizardStyle.StepCurrent.takeIf { isCurrent })) {
                    button(onClick = { if (isOpen) onStage(railStage) }, mod = modify(WizardStyle.Dot, Clickable.takeIf { isOpen })) {
                        if (isDone) icon(SvgFile.Check.small, IconSize(3)) else +"${index + 1}"
                    }
                    if (isCurrent) row(WizardStyle.Marker) { }
                    textBlock(railStage.label, WizardStyle.StepLabel)
                }
            }
        }
    }

    fun mountStage(value: Stage) {
        stageView?.dispose()
        stageView = mountChildView("wizardStage", stageMount) { block(value) }
    }

    drawTitle(title.now)
    drawRail(shown, isLocked?.now ?: false)
    mountStage(shown)

    launchEffect("wizardCard > title") {
        title.flow.collect { drawTitle(it) }
    }

    launchEffect("wizardCard > stage") {
        stage.flow.combine(isLocked?.flow ?: flowOf(false)) { value, isRailLocked -> value to isRailLocked }
            .collect { (value, isRailLocked) ->
                if (value == shown) return@collect drawRail(value, isRailLocked)
                val direction = if (value.ordinal > shown.ordinal) PrestoType.WizardForward else PrestoType.WizardBackward
                shown = value
                this@wizardCardOf.viewTransition(card, setOf(PrestoType.Wizard, direction)) {
                    drawRail(value, isRailLocked)
                    mountStage(value)
                }
            }
    }

    return card
}

/** Renders the [question] a wizard's stage opens with, and its [hint] beneath when given. */
fun ViewScope.wizardAsk(question: String, hint: String? = null) = column(WizardStyle.Ask) {
    heading(HeadingLevel.H2, question, WizardStyle.Question)
    hint?.let { textBlock(it, WizardStyle.Hint) }
}

/**
 * Renders the foot of a wizard's stage: [back] when given, and the primary action [next], which names the next step,
 * disabled while [isEnabled] is off, and showing that it works while [isBusy]. A [message] shows over them.
 */
fun ViewScope.wizardFoot(
    next: MenuAction,
    back: MenuAction? = null,
    isEnabled: Tap<Boolean>? = null,
    isBusy: Boolean = false,
    message: Tap<UIMessage?>? = null,
) = row(WizardStyle.Foot) {
    message?.let { row(WizardStyle.Message) { messageBox(it) } }
    if (back != null) button(back.label, back.onClick, back.mod ?: Secondary, flair = SvgFile.ArrowLeft)
    else row { }
    val button = button(next.label, { if (!isBusy && isEnabled?.now != false) next.onClick() }, modify(next.mod ?: Primary, WizardStyle.Next)) {
        disabled = isBusy || isEnabled?.now == false
        if (isBusy) span(WizardStyle.Spinner.identifier) { }
    }
    if (!isBusy) isEnabled?.let {
        launchEffect("wizardFoot > enabled") { it.flow.collect { isOn -> button.disabled = !isOn } }
    }
}
