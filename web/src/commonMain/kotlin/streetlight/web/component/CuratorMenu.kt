package streetlight.web.component

import kabinet.utils.toMetricString
import koala.SvgFile
import koala.modifier.*
import koala.component.box
import koala.component.button
import koala.component.column
import koala.component.icon
import koala.modifier.jsonAttributeOf
import koala.modifier.setAttribute
import koala.page.setJsonData
import koala.modifier.setPopoverTarget
import koala.component.textBlock
import koala.modifier.idAttributeOf
import koala.interop.ThisElement
import kotlinx.html.BUTTON
import kotlinx.html.CoreAttributeGroupFacade
import kotlinx.html.DIV
import kotlinx.html.FlowContent
import kotlinx.html.onClick
import streetlight.model.data.CuratorStatus
import streetlight.model.data.FeedMark
import streetlight.model.data.MarkId
import streetlight.model.data.CuratorType
import streetlight.web.interop.AppFun
import streetlight.web.page.PopoverId

/** The attributes a post's curator badge and menu are found and updated by. */
object CuratorMenu {
    val PostLean = Class("post-lean")
    val CuratorJson = jsonAttributeOf<CuratorStatus>("curator")
    val MarkIndicatorId = idAttributeOf("mark-indicator-id") { MarkId(it) }
    val MarkTallyId = idAttributeOf("mark-tally-id") { MarkId(it) }
    val MarkButtonId = idAttributeOf("mark-button-id") { MarkId(it) }
    val MarkBarId = idAttributeOf("mark-bar-id") { MarkId(it) }

    /** The text of a post's lean: the sum, or a dot when there is none. */
    fun postLeanTextOf(sum: Int?) = sum?.takeIf { it != 0 }?.toMetricString() ?: "•"
}

//language="CSS"
val CuratorMenuStyle get() = with(CuratorMenu) {"""
$MarkButtonId {
    transition: ${MagicStyle.Transition.BackgroundColor};
    
    &${Attribute.IsOn.to(true)} { 
        background-color: ${KoalaVar.SystemBg} !important;
    }
}
"""}

/** The mark badge of a post, by its curator's type. */
fun FlowContent.curatorBadge(curator: CuratorStatus) {
    when (curator.curatorType) {
        CuratorType.Polar -> polarBadge(curator)
        CuratorType.Multi -> multiBadge(curator)
        CuratorType.Single -> singleBadge(curator)
    }
}

/** Up and down mark buttons around the post's lean, which opens the curator menu. */
fun FlowContent.polarBadge(curator: CuratorStatus) {
    val upMark = curator.marks.first { it.lean.value > 0 }
    val downMark = curator.marks.first { it.lean.value < 0 }
    box(modify(Width(10), BorderRadius50P, Outline, MoonShadow, OverflowClip, CardBg, OpacityHigh)) {
        column(Gap0) {
            button(modify(Flex1, HoverBg)) {
                configureMarkButton(upMark)
                onClick = AppFun.UpdateMark.invokeJs(ThisElement)
            }
            // spacer(modify(Height2Px, InkBg, OpacityHalf))
            button(modify(Flex1, HoverBg)) {
                configureMarkButton(downMark)
                onClick = AppFun.UpdateMark.invokeJs(ThisElement)
            }
        }
        column(modify(Gap0, AlignItemsCenter, JustifyContentCenter, ZIndex1, PointerEventsNone)) {
            icon(SvgFile.ChevronUp.small, Height(3)) {
                configMarkIndicator(upMark)
            }
            button(modify(Height(3), MinWidth(6), FlexColumn, JustifyContentCenter, VoidBg, Css.BorderRadius.curve(1.5), PointerEventsAuto, Outline)) {
                setPopoverTarget(PopoverId.Curator)
                textBlock(mod = modify(TextAlignCenter, TextSmall)) {
                    configurePostLeanText(curator)
                }
            }
            icon(SvgFile.ChevronDown.small, Height(3)) {
                configMarkIndicator(downMark)
            }
        }
    }
}

fun BUTTON.configureMarkButton(mark: FeedMark) {
    setAttribute(CuratorMenu.MarkButtonId.to(mark.markId))
    setAttribute(Attribute.IsOn.to(mark.isMarked))
}

// td: may not need this
fun CoreAttributeGroupFacade.configMarkIndicator(mark: FeedMark) {
    setAttribute(CuratorMenu.MarkIndicatorId.to(mark.markId))
    setAttribute(Attribute.IsOn.to(mark.isMarked))
}

fun CoreAttributeGroupFacade.configureMarkTallyText(mark: FeedMark) {
    setAttribute(CuratorMenu.MarkTallyId.to(mark.markId))
    +mark.count.toMetricString()
}

fun CoreAttributeGroupFacade.configurePostLeanText(curator: CuratorStatus) {
    addModifiers(CuratorMenu.PostLean)
    +CuratorMenu.postLeanTextOf(curator.postLean)
}

fun DIV.configureMarkBar(mark: FeedMark) {
    setAttribute(CuratorMenu.MarkBarId.to(mark.markId))
}

/** The post's lean, opening the curator menu to choose among its marks. */
fun FlowContent.multiBadge(curator: CuratorStatus) {
    button {
        setJsonData(CuratorMenu.CuratorJson, curator)
        setPopoverTarget(PopoverId.Curator)
        column(modify(Width(10), BorderRadius50P, Outline, ZenBg, MoonShadow, AlignItemsCenter, JustifyContentCenter, Gap2Px, OverflowClip)) {
            icon(SvgFile.Flame.small, modify(Height(2), OpacityLow))
            textBlock(curator.postLean.toMetricString(), modify(PaddingX(2), VoidBg, BorderRadiusPill))
            icon(SvgFile.ArrowsSort.small, modify(Height(2), OpacityLow))
        }
    }
}

fun FlowContent.singleBadge(curator: CuratorStatus) {
    button {
        column(modify(Width(10), BorderRadius50P, Outline, ZenBg, MoonShadow, AlignItemsCenter, JustifyContentCenter, Gap2Px, OverflowClip)) {
            icon(SvgFile.Flame.small, modify(Height(2), OpacityLow))
            textBlock(curator.postLean.toMetricString(), modify(PaddingX(2), VoidBg, BorderRadiusPill))
            icon(SvgFile.ChevronUp.small, modify(Height(2), OpacityLow))
        }
    }
}