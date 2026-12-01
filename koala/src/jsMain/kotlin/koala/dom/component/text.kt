package koala.dom.component

import koala.model.HeadingLevel
import koala.modifier.*
import kotlinx.html.EM
import kotlinx.html.P
import kotlinx.html.SPAN
import kotlinx.html.STRONG
import kotlinx.html.js.h1
import kotlinx.html.js.h2
import kotlinx.html.js.h3
import kotlinx.html.js.h4
import kotlinx.html.js.h5
import kotlinx.html.js.h6
import kotlinx.html.js.p
import web.html.HTMLHeadingElement
import web.html.HTMLParagraphElement
import kotlinx.html.js.em as emTag
import kotlinx.html.js.strong as strongTag
import kotlinx.html.js.span as spanTag
import koala.dom.AppendScope
import koala.dom.asWeb
import koala.component.p

/** [text] as a paragraph. */
fun AppendScope.textBlock(
    text: String = "",
    mod: Modifier? = null,
    block: (P.() -> Unit)? = null
) = p {
    addModifiers(mod)
    +text
    block?.invoke(this)
}.unsafeCast<HTMLParagraphElement>()

/** [text] as a heading of [level]. */
fun AppendScope.heading(level: HeadingLevel, text: String, mod: Modifier? = null): HTMLHeadingElement = when (level) {
    HeadingLevel.H1 -> h1 { addModifiers(mod); +text }
    HeadingLevel.H2 -> h2 { addModifiers(mod); +text }
    HeadingLevel.H3 -> h3 { addModifiers(mod); +text }
    HeadingLevel.H4 -> h4 { addModifiers(mod); +text }
    HeadingLevel.H5 -> h5 { addModifiers(mod); +text }
    HeadingLevel.H6 -> h6 { addModifiers(mod); +text }
}.unsafeCast<HTMLHeadingElement>()

fun AppendScope.em(
    text: String = "",
    mod: Modifier? = null,
    block: EM.() -> Unit = { }
) = emTag {
    addModifiers(mod)
    +text
    block()
}

fun AppendScope.strong(
    text: String = "",
    mod: Modifier? = null,
    block: STRONG.() -> Unit = { }
) = strongTag {
    addModifiers(mod)
    +text
    block()
}

fun AppendScope.span(
    text: String = "",
    mod: Modifier? = null,
    block: SPAN.() -> Unit = { }
) = spanTag {
    addModifiers(mod)
    +text
    block()
}.asWeb()