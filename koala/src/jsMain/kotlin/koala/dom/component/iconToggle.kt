package koala.dom.component

import kampfire.model.Tap
import koala.Svg
import koala.component.IconStyle
import koala.dom.ViewScope
import koala.modifier.*
import kotlinx.coroutines.launch
import web.html.HTMLButtonElement
import web.html.HTMLDivElement

/**
 * A button labeled [label] showing [onSvg] while [isOnState] is on and [offSvg] while off, with [pressedMod] while on,
 * calling [onClick] when clicked. It reads to assistive technology as a toggle, pressed while on.
 */
fun ViewScope.iconToggle(
    label: String,
    isOnState: Tap<Boolean>,
    onSvg: Svg,
    offSvg: Svg,
    onClick: () -> Unit,
    mod: Modifier? = null,
    iconMod: Modifier? = IconStyle.DefaultMod,
    pressedMod: Modifier? = null,
): HTMLButtonElement {
    lateinit var iconElement: HTMLDivElement
    val element = button(onClick, modify(Attribute.AriaLabel.to(label), mod)) {
        iconElement = icon(offSvg, iconMod)
    }

    fun show(isOn: Boolean) {
        element.setAttribute("aria-pressed", isOn.toString())
        iconElement.modify(Css.MaskUrl.of(if (isOn) onSvg else offSvg))
        pressedMod?.let { if (isOn) element.modify(it) else element.unmodify(it) }
    }

    show(isOnState.now)
    contentScope.launch { isOnState.flow.collect { show(it) } }
    return element
}
