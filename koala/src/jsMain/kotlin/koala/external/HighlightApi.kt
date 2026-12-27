package koala.external

import web.html.HTMLElement

/** highlight.js, which is there once its script has loaded. */
external object hljs {
    /** The definition of the language [name], or `null` for one it does not know. */
    fun getLanguage(name: String): Any?

    /** Wraps each part of the code in [element] in a span, by the `language-foo` class of the element. */
    fun highlightElement(element: HTMLElement)
}
