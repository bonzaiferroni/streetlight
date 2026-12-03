@file:Suppress("CssInvalidPropertyValue", "CssInvalidFunction")

package koala.component

import koala.interop.InlineJs
import koala.modifier.*
import kotlinx.html.A
import kotlinx.html.BUTTON
import kotlinx.html.DIV
import kotlinx.html.FlowContent
import kotlinx.html.div
import kotlinx.html.onClick
import koala.page.Id
import koala.page.setId

/**
 * A popover with [id], positioned against [anchor] or the anchor of its id.
 *
 * A manual popover, with [isManual], stays open until something closes it.
 */
fun FlowContent.popover(
    id: Id,
    mod: Modifier? = null,
    anchor: PositionAnchor? = null,
    isManual: Boolean = false,
    block: DIV.() -> Unit
) {
    div {
        configurePopover(id, mod, anchor, isManual, block)
    }
}

/** Configures this element as a [popover]. */
fun DIV.configurePopover(
    id: Id,
    mod: Modifier? = null,
    anchor: PositionAnchor? = null,
    isManual: Boolean = false,
    block: DIV.() -> Unit
) {
    addModifiers(Popover.Class, mod)
    setId(id)
    setStyle(Css.PositionAnchor.of(anchor ?: id.toPositionAnchor()))
    setAttribute(Attribute.Popover.to(if (isManual) "manual" else "auto"))
    block()
}

/** A [popover] styled as a card. */
fun FlowContent.popoverCard(
    mod: Modifier? = null,
    content: DIV.() -> Unit = {}
) {
    card(modify(Popover.CardMod, mod)) {
        content()
    }
}

/** Makes a click on this button hide the popover with [id]. */
fun BUTTON.closePopoverOnClick(id: Id) {
    setPopoverTarget(id, action = "hide")
}

/** Makes a click on this link hide the popover with [id]. */
fun A.closePopoverOnClick(id: Id) {
    onClick = InlineJs.closePopover(id).block
}

object Popover {
    val Class = Class("popover")
    val TargetAction = stringAttributeOf("popovertargetaction")

    val CardMod = modify(BlurBackdropBig, BorderRadius3, BorderSolid2Px, AutoMagic, Scale, OverflowClip, Padding(0))
}

// language="CSS"
val PopoverCss get() = """
${Popover.Class} {
    position: fixed;
    inset: auto;
    top: anchor(bottom);
    justify-self: anchor-center;
    border: none;
    background: none;
    color: inherit;
    /* the browser's auto never scrolls a popover sized to its content, it only clips the shadows of what it holds */
    overflow: visible;
}

${Popover.Class}$Magic {
    transition: 
        opacity 200ms ease-in-out, 
        transform 200ms ease-in-out, 
        filter 200ms ease-out, 
        display 200ms allow-discrete;
}

${Popover.Class}$Magic:popover-open {
    opacity: 1;
}

${Popover.Class}$Magic$Blur:popover-open {
    filter: blur(0px);
}

${Popover.Class}$Magic$SlideDown:popover-open,
${Popover.Class}$Magic$SlideRight:popover-open,
${Popover.Class}$Magic$SlideLeft:popover-open,
${Popover.Class}$Magic$SlideUp:popover-open {
    transform: translate(0px, 0px);
}

@starting-style {
    ${Popover.Class}$Magic:popover-open {
        opacity: 0;
    }
    
    ${Popover.Class}$Magic$Blur:popover-open {
        filter: ${MagicStyle.MagicBlur};
    }
    
    ${Popover.Class}$Magic$SlideUp:popover-open {
        transform: translate(0px, 20px);
    }
    
    ${Popover.Class}$Magic$SlideLeft:popover-open {
        transform: translate(20px, 0px);
    }
    
    ${Popover.Class}$Magic$SlideRight:popover-open {
        transform: translate(-20px, 0px);
    }
}
"""