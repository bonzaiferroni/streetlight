package koala.dom.component

import kampfire.model.MutableTap
import kampfire.model.Tap
import kampfire.model.tapOf
import koala.SvgFile
import koala.component.CheckChipStyle
import koala.dom.ViewScope
import koala.dom.launchEffect
import koala.modifier.*
import web.html.HTMLButtonElement

/**
 * A chip labeled [label] that turns [field] on or off, showing a check while on and a cross while off. It reads to
 * assistive technology as a toggle, pressed while on, and is disabled while [isEnabled] is off.
 */
fun ViewScope.checkChip(
    field: MutableTap<Boolean>,
    label: String,
    isEnabled: Tap<Boolean>? = null,
    mod: Modifier? = null,
): HTMLButtonElement {
    val element = button({ field.set(!field.now) }, modify(CheckChipStyle.Chip, mod)) {
        icon(field.tapOf { if (it) SvgFile.Check.small else SvgFile.X.small }, SmallIconHeight)
        +label
    }

    fun display(isOn: Boolean) = element.setAttribute("aria-pressed", isOn.toString())

    display(field.now)
    element.disabled = isEnabled?.now == false
    launchEffect("checkChip") {
        field.flow.collect { display(it) }
    }
    isEnabled?.let {
        launchEffect("checkChip > enabled") {
            it.flow.collect { isOn -> element.disabled = !isOn }
        }
    }
    return element
}
