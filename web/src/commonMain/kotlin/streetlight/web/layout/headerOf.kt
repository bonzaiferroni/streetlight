package streetlight.web.layout

import koala.modifier.*
import kotlinx.html.DIV
import kotlinx.html.FlowContent
import streetlight.model.data.Galaxy
import streetlight.model.data.HeaderBlock
import streetlight.model.data.Location
import streetlight.model.data.Media
import streetlight.model.data.Star
import streetlight.model.data.toDetails
import streetlight.web.component.createPostMenu
import streetlight.web.component.galaxyMenu
import koala.component.*
import koala.markdown.*

fun FlowContent.headerOf(
    location: Location,
    header: HeaderBlock = HeaderBlock(),
    mod: Modifier? = null,
    block: DIV.() -> Unit = {}
) {
    // headerImage(location.name, location.images.medium, modifiers, block)
    entityHeader(
        entity = location,
        descriptor = "at",
        header = header,
        mod = mod,
        block = block
    )
}

fun FlowContent.headerOf(
    galaxy: Galaxy,
    header: HeaderBlock = HeaderBlock(),
    mod: Modifier? = null,
    block: DIV.() -> Unit = {}
) {
    column {
        entityHeader(
            entity = galaxy,
            descriptor = "a galaxy",
            cells = galaxy.toDetails().filter { it.text != galaxy.tagline },
            header = header,
            mod = mod,
            // editRoute = GalaxyConfigRoute(galaxy.slug),
            block = block
        )
        row(JustifyContentSpaceBetween) {
            galaxyMenu()
            createPostMenu(galaxy)
        }
    }
}

fun FlowContent.headerOf(
    star: Star,
    header: HeaderBlock = HeaderBlock(),
) {
    entityHeader(star, star.descriptor, header = header)
}

fun FlowContent.headerOf(media: Media) {
    column {
        media.title?.let {
            heading2(it, modify(TextAlignCenter, AntiShadow, LineHeight115, MarginTop(4)))
        }

        media.image?.let {
            column(modify(SideBorder, BorderRadius1)) {
                image(it, modify(AlignSelfCenter, MaxHeight(96), BorderRadius2, MoonShadow))
            }
        }

        card(modify(OverflowClip, Gap0, ZenBg, Padding(0))) {
            cellGrid(listOf(starCell(media.username), postedAtCell(media.createdAt)))

            media.text?.let {
                column(modify(Padding(2), AlignSelfCenter, MaxWidthTextBody, TextLarge)) {
                    markdown(it)
                }
            }
        }
    }
}