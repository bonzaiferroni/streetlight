package streetlight.web.layout

import koala.dom.AppendScope
import koala.dom.component.row
import koala.modifier.*
import kotlinx.html.DIV

/** A [columnRow] built directly in a view. */
fun AppendScope.columnRow(
    mod: Modifier? = null,
    content: DIV.() -> Unit,
) = row(modify(BodyStyle.ColumnRow, mod), content)
