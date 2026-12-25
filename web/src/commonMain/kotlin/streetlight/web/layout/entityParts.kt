package streetlight.web.layout

import koala.modifier.*
import kotlinx.html.FlowContent
import streetlight.model.data.CuratorStatus
import streetlight.model.data.Entity
import streetlight.model.data.EntityRef
import koala.model.ExtraLink
import streetlight.web.component.curatorBadge
import streetlight.web.component.postMenu
import koala.component.*
import koala.markdown.*
import streetlight.web.model.flair
import streetlight.web.model.toEntityRef
import streetlight.web.model.toFlair
import streetlight.web.model.toRoute
import streetlight.model.data.EntityDetail
import streetlight.web.model.fg

/**
 * The image of [entity], with [featureMod] on the image itself. It opens the [EntityDialog] for [ref], and links
 * to the entity's page when [ref] is `null`.
 */
fun FlowContent.entityImage(
    entity: Entity,
    mod: Modifier? = null,
    featureMod: Modifier? = null,
    ref: EntityRef? = entity.toEntityRef(),
) {
    when (ref) {
        null -> navigationIfNotNull(entity.toRoute(), mod) {
            containImage(entity.image, featureMod, alt = entity.label)
        }
        else -> div(mod) {
            setEntityRef(ref)
            containImage(entity.image, featureMod, alt = "")
        }
    }
}

/** The heading of [entity], linking to its source when it has one and to its page otherwise. */
fun FlowContent.entityHeading(entity: Entity, mod: Modifier? = null) {
    navigationIfNotNull(entity.url?.value ?: entity.toRoute()?.toRelativePath(), mod) {
        heading5(entity.label, modify(LineHeight115, Bold))
    }
}

/**
 * The [details] on one line, each after its label, joined by a quiet dot: each in its type's color, or the scheme
 * color, when [isColored].
 */
fun FlowContent.entityDetails(details: List<EntityDetail>, isColored: Boolean, mod: Modifier? = null) {
    if (details.isEmpty()) return
    div(mod) {
        details.forEachIndexed { index, detail ->
            if (index > 0) span(OpacityHigh) { +" · " }
            span {
                if (isColored) {
                    addModifiers(ColorSchemeFg)
                    detail.type?.let { setStyle(ColorScheme(it.fg)) }
                }
                detail.label?.let { +"$it " }
                +detail.text
            }
        }
    }
}

/** The body of [entity], cut at [limit] when given. It opens the [EntityDialog] for [ref] when given. */
fun FlowContent.entitySummary(
    entity: Entity,
    mod: Modifier? = null,
    limit: Int? = null,
    ref: EntityRef? = entity.toEntityRef(),
) {
    markdown(entity.body, mod, limit) {
        ref?.let { setEntityRef(it) }
    }
}

/** The flair of [entity] with [flairMod], or the marks of [curator] in its place. */
fun FlowContent.entityBadge(
    entity: Entity,
    curator: CuratorStatus? = null,
    mod: Modifier? = null,
    flairMod: Modifier? = null,
    postMenuMod: Modifier? = null,
) {
    div(mod) {
        when (curator) {
            null -> magicIcon(entity.toFlair(), modify(flairMod, ColorSchemeFg, OpacityLow))
            else -> curatorBadge(curator)
        }
        // a post's menu, for reporting or removing it, sits on the badge when [postMenuMod] places it
        val post = entity.post
        if (post != null && postMenuMod != null) postMenu(post.postId, post.username, postMenuMod)
    }
}

/** A button for each of [links]. */
fun FlowContent.entityLinks(
    links: List<ExtraLink>?,
    mod: Modifier? = null,
) {
    div(mod) {
        links?.forEach { link ->
            btn(link.label, link.url, Zen)
        }
    }
}
