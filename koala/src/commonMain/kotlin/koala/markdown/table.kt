package koala.markdown

import koala.modifier.KoalaVar
import koala.modifier.TypographyStyle


// language="CSS"
val TableCss get() = """
${MarkdownStyle.Container} th,
${MarkdownStyle.Container} td {
    padding: .5rem 0.75rem;
    font-size: ${TypographyStyle.ParagraphSize};
}

/* a border rather than an outline, so the column lines end at its inner edge */
${MarkdownStyle.Container} table {
    border-collapse: separate;
    border-spacing: 0;
    border: 2px solid ${KoalaVar.OutlineMidFg};
    border-radius: ${KoalaVar.CurveUnit};
    background: ${KoalaVar.ZenBg};
    background-clip: padding-box;
    box-shadow: ${KoalaVar.MoonShadow};
    overflow: clip;
}

/* a unit beyond the block spacing, on what follows so a table that ends the markdown adds nothing */
${MarkdownStyle.Block} > table + * {
    margin-top: var(--unit-2);
}

${MarkdownStyle.Container} th + th,
${MarkdownStyle.Container} td + td {
    border-left: 2px solid ${KoalaVar.OutlineMidFg};
}

${MarkdownStyle.Container} th {
    text-align: inherit;
    background: ${KoalaVar.ZenBg};
}
"""
