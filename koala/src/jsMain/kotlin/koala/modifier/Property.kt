package koala.modifier

import web.cssom.CSSStyleDeclaration
import web.cssom.ElementCSSInlineStyle
import web.html.HTMLElement

/** Sets [style] in this declaration. */
fun <T: Any> CSSStyleDeclaration.setStyle(style: StyleValue<T>) =
    setProperty(style.style.identifier, style.stringValue)

/** Sets [style] in the element's inline style. */
fun <T: Any> HTMLElement.setStyle(style: StyleValue<T>): ElementCSSInlineStyle {
    this.style.setProperty(style.style.identifier, style.stringValue)
    return this
}

/** Removes [style] from the element's inline style. */
fun <T: Any> HTMLElement.removeStyle(style: Style<T>): HTMLElement {
    this.style.removeProperty(style.identifier)
    return this
}

/** Sets [style] to [value], or removes it when [value] is `null`. */
fun <T: Any> HTMLElement.setStyle(style: Style<T>, value: T?) {
    when (value) {
        null -> removeStyle(style)
        else -> setStyle(style.of(value))
    }
}