package koala.dom.component

import koala.SvgPack
import koala.Svg
import kampfire.model.Tap
import kampfire.model.Url
import koala.modifier.Modifier
import koala.modifier.modify
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.html.A
import kotlinx.html.BUTTON
import kotlinx.html.js.button
import web.events.Event
import web.events.addEventListener
import web.html.HTMLButtonElement
import web.pointer.CLICK
import web.pointer.PointerEvent
import koala.dom.AppendScope
import koala.dom.ViewScope
import koala.dom.asWeb
import koala.dom.onClick
import koala.dom.onClickEvent
import koala.component.BtnStyle
import koala.component.IconStyle
import koala.component.btn
import koala.component.configureButton
import koala.component.configureElementButton
import koala.component.configureSvgButton

/** A button styled as a btn, showing [text] after an optional [flair], calling [onClick] when clicked. */
fun AppendScope.button(
    text: String,
    onClick: (() -> Unit)? = null,
    mod: Modifier? = null,
    onClickEvent: ((Event) -> Unit)? = null,
    flair: SvgPack? = null,
    block: BUTTON.() -> Unit = {},
): HTMLButtonElement {
    val element = button {
        configureButton(text, mod, flair, block)
    }.asWeb()

    configureButtonEvents(
        element = element,
        onClick = onClick,
        onClickEvent = onClickEvent,
    )

    return element
}

/** A button showing only the icon [svg], named [ariaLabel] for a screen reader, calling [onClick] when clicked. */
fun AppendScope.button(
    svg: Svg,
    ariaLabel: String,
    onClick: (() -> Unit)? = null,
    mod: Modifier = IconStyle.DefaultMod,
    onClickEvent: ((Event) -> Unit)? = null,
    block: BUTTON.() -> Unit = {},
): HTMLButtonElement {
    val element = button {
        configureSvgButton(svg, ariaLabel, mod, block)
    }.asWeb()

    configureButtonEvents(
        element = element,
        onClick = onClick,
        onClickEvent = onClickEvent,
    )

    return element
}

/** A button with no appearance of its own, holding what [block] builds, calling [onClick] when clicked. */
fun AppendScope.button(
    onClick: (() -> Unit)? = null,
    mod: Modifier? = null,
    onClickEvent: ((Event) -> Unit)? = null,
    block: BUTTON.() -> Unit = {},
): HTMLButtonElement {
    val element = button {
        configureElementButton(mod, block)
    }.asWeb()

    configureButtonEvents(
        element = element,
        onClick = onClick,
        onClickEvent = onClickEvent,
    )

    return element
}

/** A link to [url] styled as a btn. */
fun AppendScope.button(
    label: String,
    url: Url,
    mod: Modifier? = null,
    config: A.() -> Unit = { }
) = navigation(url.value, modify(mod, BtnStyle.Class)) {
    config()
    span {
        +label
    }
}

private fun configureButtonEvents(
    element: HTMLButtonElement,
    onClick: (() -> Unit)? = null,
    onClickEvent: ((Event) -> Unit)? = null,
) {
    onClickEvent?.let {
        element.addEventListener(PointerEvent.CLICK, it)
    }

    onClick?.let {
        element.addEventListener(PointerEvent.CLICK, { it() })
    }
}

/** Enables [element] while [flow] emits `true`. */
@Deprecated("use field")
fun ViewScope.configureEnabledFlow(
    element: HTMLButtonElement,
    flow: Flow<Boolean>? = null,
) {
    flow?.let {
        contentScope.launch {
            it.collect { isEnabled ->
                element.disabled = !isEnabled
            }
        }
    }
}

/** Enables [element] while [tap] is `true`. */
fun ViewScope.configureEnabledFlow(
    element: HTMLButtonElement,
    tap: Tap<Boolean>,
) {
    element.disabled = tap.now
    contentScope.launch {
        tap.flow.collect { isEnabled ->
            element.disabled = !isEnabled
        }
    }
}