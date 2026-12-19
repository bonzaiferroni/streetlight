package koala.component

import koala.Svg
import koala.SvgPack
import koala.modifier.*
import kotlinx.html.BUTTON
import kotlinx.html.FlowContent
import kotlinx.html.button as buttonTag

/** A button styled as a [btn], showing [text] after an optional [flair]. */
fun FlowContent.button(
    text: String,
    mod: Modifier? = null,
    flair: SvgPack? = null,
    block: BUTTON.() -> Unit = {}
) {
    buttonTag {
        configureButton(text, mod, flair, block)
    }
}

/** Configures this element as a button styled as a [btn], showing [text] after an optional [flair]. */
fun BUTTON.configureButton(
    text: String,
    mod: Modifier? = null,
    flair: SvgPack? = null,
    block: BUTTON.() -> Unit = {}
) {
    addModifiers(BtnStyle.Class, mod)
    block()
    flair?.let { flairIcon(it) }
    span {
        +text
    }
}

/** A button showing only the icon [svg], named [ariaLabel] for a screen reader. */
fun FlowContent.button(
    svg: Svg,
    ariaLabel: String,
    mod: Modifier? = null,
    block: BUTTON.() -> Unit = {}
) {
    buttonTag {
        configureSvgButton(svg, ariaLabel, mod, block)
    }
}

/** Configures this element as a button showing only the icon [svg], named [ariaLabel] for a screen reader. */
fun BUTTON.configureSvgButton(
    svg: Svg,
    ariaLabel: String,
    mod: Modifier? = null,
    block: BUTTON.() -> Unit = {}
) {
    addModifiers(BtnStyle.IconClass, modify(IconStyle.Icon, mod))
    setStyle(Css.MaskUrl.of(svg))
    setAriaLabel(ariaLabel)
    block()
}

/** A button with no appearance of its own, holding whatever [block] builds. */
fun FlowContent.button(
    mod: Modifier? = null,
    block: BUTTON.() -> Unit = {}
) {
    buttonTag {
        configureElementButton(mod, block)
    }
}

/** Configures this element as a button with no appearance of its own. */
fun BUTTON.configureElementButton(
    mod: Modifier? = null,
    block: BUTTON.() -> Unit = {}
) {
    addModifiers(BtnStyle.ElementClass, mod)
    block()
}

/** The [flair] of a [btn], as an icon in a span. */
internal fun FlowContent.flairIcon(flair: SvgPack) {
    span(modify(IconStyle.Icon, BtnStyle.Flair, SmallIconHeight)) {
        setStyle(Css.MaskUrl.of(flair.small))
    }
}

object BtnStyle {
    val Class = Class("btn")
    val Flair = Class("btn-flair")
    val IconClass = Class("icon-button")
    val ElementClass = Class("element-button")
}

// language="CSS"
val IconButtonCss get() = """
${BtnStyle.IconClass} {
    color: inherit;
    transition: ${MagicStyle.Transition.BackgroundColor};
}

${BtnStyle.IconClass}:hover {
    background-color: rgb(${KoalaVar.Accent});
    cursor: pointer;
}

${BtnStyle.ElementClass} {
    display: inline-flex;
    appearance: none;
    -webkit-appearance: none;

    background: none;
    border: none;
    padding: 0;
    margin: 0;

    font: inherit;
    color: inherit;
    text-align: inherit;

    outline: none;

    cursor: pointer;
}

${BtnStyle.ElementClass}:focus-visible {
    outline: 2px solid currentColor;
}
"""