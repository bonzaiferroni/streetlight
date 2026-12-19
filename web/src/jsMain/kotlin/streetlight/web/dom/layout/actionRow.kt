package streetlight.web.dom.layout

import kampfire.model.Url
import koala.SvgFile
import koala.component.buttonPopover
import koala.component.column
import koala.component.heading5
import koala.component.navigationIfNotNull
import koala.component.textBlock
import koala.dom.AppendScope
import koala.dom.component.*
import koala.model.IconAction
import koala.model.MenuAction
import koala.model.WebRoute
import koala.modifier.*
import streetlight.model.data.Entity
import streetlight.web.model.toRoute
import kotlinx.html.DIV
import kotlinx.html.FlowContent
import web.html.HTMLElement

fun AppendScope.actionRow(
    entity: Entity,
    actions: List<MenuAction>? = null,
    popoverActions: List<MenuAction>? = null,
    icons: List<IconAction>? = null,
) = actionRow(entity.label, entity.image?.thumb, entity.toRoute(), actions, popoverActions, icons = icons)

/**
 * A row showing the thumb at [imageUrl] and [label], modified by [labelMod], with any [subtitle] below it in small,
 * faint text, linked to [route] when given, beside its [actions], then its [icons], over [background].
 */
fun AppendScope.actionRow(
    label: String,
    imageUrl: Url? = null,
    route: WebRoute? = null,
    actions: List<MenuAction>? = null,
    popoverActions: List<MenuAction>? = null,
    labelMod: Modifier? = null,
    icons: List<IconAction>? = null,
    subtitle: String? = null,
    background: Modifier? = ZenBg,
) = actionRowOf(background, actions, icons, popoverActions) {
    image(imageUrl, modify(Height(5), BorderRadius1, OverflowClip))
    navigationIfNotNull(route, Flex1) { actionLabel(label, subtitle, labelMod) }
}

/**
 * A row showing [label], modified by [labelMod], with any [subtitle] below it in small, faint text, as a button that
 * hands itself to [onClick], beside its [actions], then its [icons], over [background].
 */
fun AppendScope.actionRow(
    label: String,
    onClick: (HTMLElement) -> Unit,
    actions: List<MenuAction>? = null,
    labelMod: Modifier? = null,
    icons: List<IconAction>? = null,
    subtitle: String? = null,
    background: Modifier? = ZenBg,
) = actionRowOf(background, actions, icons, null) {
    lateinit var element: HTMLElement
    element = button({ onClick(element) }, modify(Flex1, TextAlignLeft)) { actionLabel(label, subtitle, labelMod) }
}

/**
 * The row of an [actionRow] over [background]: what [label] builds, its label taking the free space, then its [actions],
 * [icons] and [popoverActions].
 */
private fun AppendScope.actionRowOf(
    background: Modifier?,
    actions: List<MenuAction>?,
    icons: List<IconAction>?,
    popoverActions: List<MenuAction>?,
    label: DIV.() -> Unit,
) {
    row(modify(AlignItemsCenter, background, Padding(1))) {
        label()
        if (!actions.isNullOrEmpty()) row { actions.forEach { menuActionButton(it) } }
        iconActionsRow(icons, SmallIconHeight)
        popoverActions?.let {
            buttonPopover(SvgFile.Dots.filled, "More actions", Height(3)) {
                textBlock("hello actions")
            }
        }
    }
}

/** The label of an [actionRow], modified by [labelMod], with any [subtitle] below it in small, faint text. */
private fun FlowContent.actionLabel(label: String, subtitle: String?, labelMod: Modifier?) {
    if (subtitle == null) heading5(label, labelMod) else column(modify(Gap0, AlignItemsStart)) {
        heading5(label, labelMod)
        textBlock(subtitle, modify(TextSmall, OpacityLow))
    }
}
