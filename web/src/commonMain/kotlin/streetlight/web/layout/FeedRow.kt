package streetlight.web.layout

import kabinet.utils.toAgoFormat
import koala.modifier.*
import kotlinx.css.px
import koala.markdown.MarkdownStyle
import kotlinx.html.DIV
import kotlinx.html.FlowContent
import kampfire.api.toMarkdown
import kotlinx.css.pct
import streetlight.model.data.CuratorStatus
import streetlight.model.data.Entity
import streetlight.model.ui.GalaxyRoute
import streetlight.web.page.AppAttribute
import streetlight.web.component.CuratorMenu
import streetlight.web.page.PopoverId
import kotlin.time.Clock
import koala.component.*
import koala.markdown.*
import streetlight.web.model.flair
import streetlight.model.data.toDetails
import streetlight.model.data.toEntityType
import streetlight.web.model.fg
import streetlight.model.data.EntityDetail

/**
 * An entity in a feed. Its layout follows the page's [FeedMode].
 *
 * A [curator] replaces the flair badge with its marks.
 */
fun FlowContent.feedRow(
    entity: Entity,
    curator: CuratorStatus? = null,
    cells: List<EntityDetail>? = entity.toDetails(),
    mod: Modifier? = null,
) {
    div(mod) {
        configureFeedRow(entity, curator, cells)
    }
}

/** Renders a [feedRow] into this div. */
fun DIV.configureFeedRow(
    entity: Entity,
    curator: CuratorStatus? = null,
    cells: List<EntityDetail>? = entity.toDetails(),
) {
    addModifiers(modify(FeedRowStyle.Base, CardBg))

    val colorScheme = entity.toEntityType()
    val (priority, rest) = cells.orEmpty().partition { it.isPriority }

    entity.post?.postId?.let {
        setAttribute(AppAttribute.PostId.to(it))
    }
    curator?.let {
        setAttribute(CuratorMenu.CuratorJson.to(it))
    }

    // each child takes a grid area, placed by FeedMode
    div(FeedRowStyle.Content) {
        setStyle(ColorScheme(colorScheme.fg))
        // td: make the image placeholder depend on post type
        entityImage(entity, modify(FeedRowStyle.Image, OverflowClip, MoonShadow), modify(FeedRowStyle.Feature, Size100P, FocusInSlow))
        column(modify(FeedRowStyle.Text, Gap(0), TextShadow, OverflowHidden)) {
            entityDetails(priority, isColored = true, modify(FeedRowStyle.Details, TextSmall, SingleLine))
            entityHeading(entity, FeedRowStyle.Heading)
            entitySummary(entity, modify(FeedRowStyle.Summary, MarginTop(2.px), TextSmall, OpacityHigh, LineHeight115))
            entityDetails(rest, isColored = false, modify(FeedRowStyle.Details, TextSmall, SingleLine, OpacityHigh))
        }
        entityBadge(entity, curator, FeedRowStyle.Badge, FeedRowStyle.Flair, modify(FeedRowStyle.PostMenu, OpacityHalf))
        cellGrid(cells, modify(FeedRowStyle.Cells, BorderRadius25, OverflowClip, Outline))
    }
}

/** The line naming who posted [entity] and when, and to which galaxy when [isUniverse]. */
fun FlowContent.postLine(entity: Entity, isUniverse: Boolean) {
    when (isUniverse) {
        true -> {
            column(modify(MarginTop(2.px), TextSmall, OpacityHigh, Gap(0))) {
                markdown(entity.body, modify(LineHeight115, FadeBottom))
            }
        }
        else -> {
            val username = entity.post?.username ?: entity.username
            val postedAt = entity.post?.createdAt ?: entity.createdAt ?: return

            column(modify(MarginTop(2.px), TextSmall, OpacityHigh, Gap(0))) {
                textBlock {
                    +"posted by "
                    when (username) {
                        null -> {
                            span("Someone", Bold)
                        }
                        else -> {
                            button {
                                setPopoverTarget(PopoverId.StarMenu)
                                setAttribute(Attribute.Username.to(username))
                                span(username.value, PrimaryFg)
                            }
                        }
                    }
                    +" "
                    span((Clock.System.now() - postedAt).toAgoFormat())
                }
            }
        }
    }
}

/** The number of rows at the top of a feed that move to their new place when the feed mode switches. */
private const val SWITCHING_ROWS = 12

/** The layouts of a feed row, chosen by the viewer with a root switch. */
enum class FeedMode { Minimal, Row, Grid }

object FeedRowStyle {
    // a site-wide setting, held on the root element
    val Mode = enumAttributeOf<FeedMode>("feed-mode")
    val Feed = Class("feed")

    val Base = Class("feed-row")
    val Content = Base.withBemElement("content")
    val Image = Base.withBemElement("image")
    val Text = Base.withBemElement("text")
    val Heading = Base.withBemElement("heading")
    val Summary = Base.withBemElement("summary")
    val Details = Base.withBemElement("details")
    val Badge = Base.withBemElement("badge")
    val Flair = Base.withBemElement("flair")
    val PostMenu = Base.withBemElement("post-menu")
    val Feature = Base.withBemElement("feature")
    val Cells = Base.withBemElement("cells")

    val Featured = Base.withBemModifier("featured")
}

val FeedRowCss get() = with(FeedRowStyle) {
    val grid = "${Mode.selector(FeedMode.Grid)} $Feed $Base, $Featured"
    val minimal = "${Mode.selector(FeedMode.Minimal)} $Feed $Base"
    //language="CSS"
    """
    
$Base {
    --row-height: ${Units(10)};
    --text-inset: calc(${KoalaVar.Unit} / 2);
    container-type: inline-size;
    padding: ${KoalaVar.Unit};
}

/* only while the feed mode switches, the first rows of a feed pair with themselves and move to the new layout; the rest
   change in place, since each named element is a snapshot the renderer must draw */
${activeTransition(PrestoType.Root)} $Feed > $Base:nth-child(-n + $SWITCHING_ROWS of $Base) {
    view-transition-name: match-element;
    view-transition-class: ${PrestoKey.Card};
}

$Content {
    display: grid;
    grid-template-columns: auto 1fr auto;
    grid-template-areas:
        "image text badge"
        "cells cells cells";
    align-items: center;
    gap: ${KoalaVar.Unit};

    @container (min-width: 960px) {
        grid-template-columns: auto 1fr auto calc(50% - ${KoalaVar.Unit} / 2);
        grid-template-areas: "image text badge cells";
    }
}

$Image {
    grid-area: image;
    align-self: start;
    width: var(--row-height);
    aspect-ratio: 1;
    border: ${KoalaVar.OutlineMid};
    border-radius: ${KoalaVar.CurveUnit};
}

$Text {
    grid-area: text;
    align-self: start;
}

/*
 * a mode that shows the summary clips the text at the row height; the fade has fixed stops, so only text that
 * reaches the clip fades, and it ends at the inset
 */
$Text:not(:where($minimal $Text)) {
    --clip: var(--row-height);
    --fade-end: calc(var(--clip) - var(--text-inset));
    max-height: var(--clip);
    padding-block: var(--text-inset);
    mask-image: linear-gradient(to bottom, black calc(var(--fade-end) - 1rem), transparent var(--fade-end));
}

/* the title holds one line, and the detail lines show only in Minimal */
$Heading h5 {
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;
}

$Details { display: none; }

/* the body sets its blocks close and its headings at its size, a step heavier than its text */
$Text ${MarkdownStyle.Container} {
    :is(h1, h2, h3, h4, h5, h6) { font-size: inherit; font-weight: 500; }

    ${MarkdownStyle.Block} > * { margin-top: 0; }
}

/* the thumbnail is cut to match a cover fit, which hides the backdrop */
$Image $Feature { object-fit: cover; }

$Badge { grid-area: badge; position: relative; }

/* the post's menu sits on the corner of the flair, so the row keeps its shape */
$PostMenu { position: absolute; right: 0; bottom: 0; }

/* a block, so the badge holds no line box below the icon */
$Flair { display: block; ${KoalaVar.IconSize.identifier}: var(--row-height); }

$Cells { grid-area: cells; margin-inline: ${KoalaVar.Unit}; }

/* the feed is one card, its rows a line apart */
$Feed {
    gap: 2px;
    border-radius: ${KoalaVar.CurveUnit};
    overflow: clip;
    box-shadow: ${KoalaVar.MoonShadow};
}

/* Grid sets its entries apart, each a card of its own in the moon's shadow, which the feed no longer casts or clips */
${Mode.selector(FeedMode.Grid)} $Feed {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
    gap: ${KoalaVar.Unit};
    overflow: visible;
    box-shadow: none;

    > :not($Base) { grid-column: 1 / -1; }

    > $Base {
        border: ${KoalaVar.OutlineLow};
        border-radius: calc(${KoalaVar.CurveUnit} * 3);
        overflow: clip;
        box-shadow: ${KoalaVar.MoonShadow};
    }
}

/* Grid and Minimal drop the border of Row */
$grid, $minimal {
    $Image { border: none; }
}

/* a featured entry takes the Grid layout in any feed */
$grid {
    --text-inset: 0px;
    padding: 0 0 ${KoalaVar.Unit};

    /* the zero-width outer columns and the gap inset the text and cells from the edges */
    $Content {
        grid-template-columns: 0 1fr auto 0;
        grid-template-areas:
            "image image image image"
            ". text badge ."
            ". cells cells .";
    }

    $Image {
        width: auto;
        aspect-ratio: 3 / 2;
        border-radius: 0;
    }

    $Image $Feature { object-fit: contain; }

    $Cells { margin-inline: 0; }
}

$Featured $Text { --clip: ${Units(24)}; }

/* the title sits between the detail lines, in place of the summary */
$minimal {
    --row-height: ${Units(8)};

    $Details { display: block; }

    $Summary { display: none; }

    $Content {
        grid-template-columns: auto 1fr auto;
        grid-template-areas: "image text badge";
    }

    $Cells { display: none; }
}

"""}