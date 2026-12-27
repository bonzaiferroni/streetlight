package koala.markdown

import koala.modifier.KoalaVar

/** The colors of the classes that highlight.js gives the parts of a code block. */
// language="CSS"
val HighlightCss get() = """
.hljs-keyword, .hljs-selector-tag, .hljs-name { color: ${KoalaVar.MagentaFg}; }
.hljs-string, .hljs-regexp, .hljs-addition { color: ${KoalaVar.SeaGreenFg}; }
.hljs-number, .hljs-literal, .hljs-symbol { color: ${KoalaVar.YellowFg}; }
.hljs-title, .hljs-section { color: ${KoalaVar.GoldFg}; }
.hljs-type, .hljs-built_in, .hljs-attr, .hljs-attribute,
.hljs-selector-class, .hljs-selector-id { color: ${KoalaVar.CyanFg}; }
.hljs-property { color: ${KoalaVar.SystemFg}; }
.hljs-meta, .hljs-template-variable { color: ${KoalaVar.YellowFg}; }
.hljs-deletion { color: ${KoalaVar.RedFg}; }
.hljs-comment { color: rgba(${KoalaVar.Ink}, .6); font-style: italic; }
"""
