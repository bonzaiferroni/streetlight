package streetlight.web.layout

import kabinet.utils.format
import kabinet.utils.toMetricString
import kabinet.utils.toAgoFormat
import kabinet.utils.toFutureFormat
import kabinet.utils.toTimeFormat
import kampfire.api.Username
import kampfire.api.isAgent
import kampfire.model.Url
import koala.Svg
import koala.SvgFile
import koala.modifier.*
import kotlinx.css.px
import kotlinx.html.DIV
import kotlinx.html.HtmlTagMarker
import kotlinx.html.FlowContent
import kotlinx.html.span
import koala.model.ExtraLink
import koala.model.WebRoute
import koala.page.Id
import kotlinx.css.Color
import kotlin.jvm.JvmInline
import kotlin.time.Instant
import koala.component.*
import streetlight.model.data.EntityType
import streetlight.web.model.fg
import streetlight.model.data.EntityDetail

/** The scope of a [cellGrid], where only cells are built, each into [div]. */
@HtmlTagMarker
@JvmInline
value class CellGridScope(val div: DIV)

/**
 * A grid of the cells [content] builds, in columns of a regular width that wrap when the grid runs out of room, the last
 * cell taking what is left of its row.
 */
fun FlowContent.cellGrid(mod: Modifier? = null, content: CellGridScope.() -> Unit) {
    div(modify(CellGrid.GridMod, mod)) {
        CellGridScope(this).content()
    }
}

/** A [cellGrid] as wide as its cells, wrapping only when they outrun the room, each wrapped row's cells growing to fill it. */
fun FlowContent.fitCellGrid(mod: Modifier? = null, content: CellGridScope.() -> Unit) =
    cellGrid(modify(CellGrid.Fit, mod), content)

/** The facts of an entity as a [cellGrid] of icon cells, each a link when it has a route or a url. Nothing renders without any. */
fun FlowContent.cellGrid(details: List<EntityDetail>?, mod: Modifier? = null) {
    if (details.isNullOrEmpty()) return
    cellGrid(mod) {
        details.forEach { detail ->
            val colorScheme = detail.type?.fg
            val content: FlowContent.() -> Unit = {
                val svg = detail.svg
                if (svg != null) iconContent(svg, detail.text, detail.label) else labelContent(detail.label.orEmpty(), detail.text)
            }
            when (val href = detail.route?.toRelativePath() ?: detail.url?.value) {
                null -> plainCell(colorScheme, content)
                else -> linkCell(href, colorScheme, content)
            }
        }
    }
}

/** A cell showing [label] in the color of [colorScheme], then [value]. */
fun CellGridScope.cell(label: String, value: String, colorScheme: Var<Color>? = null) =
    plainCell(colorScheme) { labelContent(label, value) }

/** A cell showing [label] in the color of [colorScheme], then [value], linked to [route]. */
fun CellGridScope.cell(label: String, value: String, route: WebRoute, colorScheme: Var<Color>? = null) =
    linkCell(route.toRelativePath(), colorScheme) { labelContent(label, value) }

/** A cell showing [label] in the color of [colorScheme], then [value], linked to [url]. */
fun CellGridScope.cell(label: String, value: String, url: Url, colorScheme: Var<Color>? = null) =
    linkCell(url.value, colorScheme) { labelContent(label, value) }

/** A cell showing [label] in the color of [colorScheme], then [value], that opens the popover [popoverId]. */
fun CellGridScope.cell(label: String, value: String, popoverId: Id, colorScheme: Var<Color>? = null) =
    popoverCell(popoverId, colorScheme) { labelContent(label, value) }

/** A cell showing [svg] in the color of [colorScheme], then any [label], then [value]. */
fun CellGridScope.cell(svg: Svg, value: String, label: String? = null, colorScheme: Var<Color>? = null) =
    plainCell(colorScheme) { iconContent(svg, value, label) }

/** A cell showing [svg] in the color of [colorScheme], then any [label], then [value], linked to [route]. */
fun CellGridScope.cell(svg: Svg, value: String, route: WebRoute, label: String? = null, colorScheme: Var<Color>? = null) =
    linkCell(route.toRelativePath(), colorScheme) { iconContent(svg, value, label) }

/** A cell showing [svg] in the color of [colorScheme], then any [label], then [value], linked to [url]. */
fun CellGridScope.cell(svg: Svg, value: String, url: Url, label: String? = null, colorScheme: Var<Color>? = null) =
    linkCell(url.value, colorScheme) { iconContent(svg, value, label) }

/**
 * A cell showing [svg] in the color of [colorScheme], then any [label], then [value], that opens the popover
 * [popoverId].
 */
fun CellGridScope.cell(svg: Svg, value: String, popoverId: Id, label: String? = null, colorScheme: Var<Color>? = null) =
    popoverCell(popoverId, colorScheme) { iconContent(svg, value, label) }

/** A cell in the color of [colorScheme], holding what [content] builds. */
internal fun CellGridScope.plainCell(colorScheme: Var<Color>?, content: FlowContent.() -> Unit) =
    div.row(CellGrid.CellMod) {
        colorScheme?.let { setStyle(ColorScheme(it)) }
        row(CellGrid.ContentMod) { content() }
    }

/** A cell in the color of [colorScheme] linked to [href], holding what [content] builds. */
internal fun CellGridScope.linkCell(href: String, colorScheme: Var<Color>?, content: FlowContent.() -> Unit) =
    div.navigation(href, modify(FlexRow, CellGrid.CellMod)) {
        colorScheme?.let { setStyle(ColorScheme(it)) }
        row(CellGrid.ContentMod) { content() }
    }

/** A cell in the color of [colorScheme] that opens the popover [popoverId], holding what [content] builds. */
internal fun CellGridScope.popoverCell(popoverId: Id, colorScheme: Var<Color>?, content: FlowContent.() -> Unit) =
    div.button(modify(FlexRow, CellGrid.CellMod)) {
        setPopoverTarget(popoverId)
        colorScheme?.let { setStyle(ColorScheme(it)) }
        row(CellGrid.ContentMod) { content() }
    }

/** The content of a cell: [label] in the scheme color, then [value]. */
internal fun FlowContent.labelContent(label: String, value: String) {
    span {
        addModifiers(CellGrid.LabelMod)
        +label
    }
    textBlock(value, CellGrid.TextMod)
}

/** The content of a cell: [svg] in the scheme color, then any [label] in it, then [value]. */
internal fun FlowContent.iconContent(svg: Svg, value: String, label: String?) {
    icon(svg, CellGrid.IconMod)
    label?.let {
        span {
            addModifiers(CellGrid.LabelMod)
            +it
        }
    }
    textBlock(value, CellGrid.TextMod)
}

object CellGrid {
    val Base = Class("cell-grid")
    val Fit = Base.withBemModifier("fit")
    internal val GridMod = modify(Base, MinHeight(4), MinWidth(16), TextAlignCenter, MoonShadow, SchemeBg)
    val CellMod = modify(CardBg)
    val ContentMod = modify(AlignItemsCenter, Gap(0), Padding(1))
    val IconMod = modify(MarginRight(4.px), ColorSchemeBg)
    val ButtonIconMod = OpacityHigh
    val TextMod = modify(TextSmall, SingleLine, TextOverflowEllipses, Flex1, TextAlignCenter)
    val LabelMod = modify(TextSmall, MarginRight(4.px), ColorSchemeFg)
}

//language="CSS"
val CellGridCss get() = with(CellGrid) { """
$Base {
    container-type: inline-size;
    display: flex;
    flex-wrap: wrap;
    gap: 2px;

    > * {
        --cols: 1;
        --cell-width: calc((100cqi - (var(--cols) - 1) * 2px) / var(--cols));
        width: var(--cell-width);
        height: ${Units(5)};
        min-width: 0;

        @container (width >= 258px) { --cols: 2; }
        @container (width >= 388px) { --cols: 3; }
        @container (width >= 518px) { --cols: 4; }
        @container (width >= 648px) { --cols: 5; }
        @container (width >= 778px) { --cols: 6; }
        @container (width >= 908px) { --cols: 7; }
    }

    > :last-child {
        flex-grow: 1;
    }

    > * > * {
        flex: 1;
        min-width: 0;
    }
}

/* as wide as its cells, which take a width of their own, since a container cannot be sized by its own content; the
   floor is a min-width, which the grid's measure counts as a flex basis would not, and cells that wrap grow to fill
   their row */
$Fit {
    container-type: normal;
    width: fit-content;

    > * {
        width: auto;
        min-width: 128px;
        flex: 1 0 auto;
    }
}
""" }

/** The time of day [startsAt]. */
fun startsAtCell(startsAt: Instant) = EntityDetail(startsAt.toTimeFormat(), SvgFile.Clock.small)

fun starCell(username: Username?) =
    EntityDetail(username?.value ?: "Someone", if (username?.isAgent == true) SvgFile.Robot.small else SvgFile.SomeoneSmall)

fun postedAtCell(postedAt: Instant) = EntityDetail(postedAt.toAgoFormat(), SvgFile.Clock.small)

fun linkCell(link: ExtraLink) = EntityDetail(link.label, SvgFile.Link.small, url = link.url)
