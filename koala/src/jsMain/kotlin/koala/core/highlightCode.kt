package koala.core

import js.array.asList
import koala.external.hljs
import koala.jsPath
import koala.markdown.CodeLanguage
import web.dom.ElementId
import web.dom.document
import web.html.HTMLElement
import web.html.HTMLScriptElement

private const val ScriptId = "highlight-js"

/** Colors the code blocks under [ancestor] that name a language, loading highlight.js when there are any. */
fun findAndHighlightCode(ancestor: HTMLElement) {
    val blocks = ancestor.querySelectorAll("pre > code[class*='${CodeLanguage.Prefix}']:not([data-highlighted])").asList()
        .map { it as HTMLElement }
    if (blocks.isEmpty()) return
    withHighlightJs {
        teachKotlinCalls()
        blocks.forEach { block ->
            val language = block.getAttribute("class").orEmpty().substringAfter(CodeLanguage.Prefix).substringBefore(' ')
            if (hljs.getLanguage(language) != null) hljs.highlightElement(block)
        }
    }
}

/** Runs [block] once highlight.js is there. The bundles of a page share the one script, found by its id. */
private fun withHighlightJs(block: () -> Unit) {
    if (js("typeof hljs !== 'undefined'") as Boolean) return block()
    val script = document.getElementById(ElementId(ScriptId)) ?: (document.createElement("script") as HTMLScriptElement).also {
        it.id = ElementId(ScriptId)
        it.src = "${jsPath}vendor/highlight.min.js"
        document.head.appendChild(it)
    }
    script.asDynamic().addEventListener("load", { block() })
}

private var knowsKotlinCalls = false

/**
 * Teaches highlight.js the function calls, named arguments and properties of Kotlin, which its own grammar leaves
 * plain. A name is a named argument only within parentheses, where an assignment cannot be, and a property only after
 * a dot.
 */
private fun teachKotlinCalls() {
    if (knowsKotlinCalls) return
    knowsKotlinCalls = true
    js("""
        var kotlin = hljs.getLanguage('kotlin').rawDefinition();
        var call = {
            scope: 'title.function',
            match: /\b(?!(?:if|for|while|when|catch|else|try|do|finally|init|object|return|throw|in|is|as|get|set|constructor|fun|super|this)\b)(?:[A-Za-z_]\w*(?=\()|[a-z_]\w*(?=\s?\{))/
        };
        var argument = { scope: 'attr', match: /\b[a-z_]\w*(?=\s*=(?!=))/ };
        var path = { match: /^[ \t]*(?:import|package)[ \t].*/, keywords: 'import package as' };
        var range = { match: /\.\.<?/ };
        var rangeStart = { scope: 'number', match: /\b\d+(?=\.\.)/ };
        var property = { match: [/\./, /[A-Za-z_]\w*(?!\w|[(<]|\s?\{)/], scope: { 2: 'property' } };
        var known = [path, range, rangeStart].concat(kotlin.contains, [call, property]);
        var parentheses = { begin: /\(/, end: /\)/, keywords: kotlin.keywords };
        var braces = { begin: /\{/, end: /\}/, keywords: kotlin.keywords };
        parentheses.contains = [argument].concat(known, [parentheses, braces]);
        braces.contains = known.concat([parentheses, braces]);
        kotlin.contains = known.concat([parentheses, braces]);
        hljs.registerLanguage('kotlin', function() { return kotlin; });
    """)
}
