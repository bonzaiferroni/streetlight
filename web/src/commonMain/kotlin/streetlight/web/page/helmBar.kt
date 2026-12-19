package streetlight.web.page

import koala.SvgFile
import koala.modifier.*
import kotlinx.html.FlowContent
import koala.component.*
import koala.page.*
import streetlight.web.component.starBadge

/**
 * The bar of the site and star helm buttons, each opening its popover. A button hides while its panel is shown
 * beside the content.
 */
fun FlowContent.helmBar() {
    val cardMod = modify(HelmBar.CardClass, PointerEventsAuto)
    siteHelmPopover()
    starHelmPopover()
    row(HelmBar.StickyBarId, modify(Padding(1), PrestoSelf)) {
        div(HelmBar.SiteHelmButton, cardMod) {
            setAnchorName(SiteHelm.PositionAnchor)
            button(SvgFile.Helm, "Open menu", modify(HelmBar.IconMod, PrimaryFg)) {
                setPopoverTarget(SiteHelm.popoverId)
            }
        }
        spacer(Flex1)
        div(HelmBar.StarHelmButton, cardMod) {
            setAnchorName(StarHelm.PositionAnchor)
            button(modify(AriaLabel("Open account menu"), HelmBar.IconMod)) {
                setPopoverTarget(StarHelm.PopoverId)
                starBadge()
            }
        }
    }

}

object HelmBar {
    val StickyBarId = Id("helm-bar")
    val CardClass = Class("helm-card")
    val IconMod = modify(Height(6), Aspect1, DisplayFlex, MoonDropShadow)
    val SiteHelmButton = Id("site-helm-button")
    val StarHelmButton = Id("star-helm-button")
}
