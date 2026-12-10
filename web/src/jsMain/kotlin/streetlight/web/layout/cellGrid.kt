package streetlight.web.layout

import koala.Svg
import koala.dom.AppendScope
import koala.dom.component.button
import koala.component.row
import koala.modifier.*
import kotlinx.css.Color

/** A cell showing [label] in the color of [colorScheme], then [value], that calls [onClick] when clicked. */
fun CellGridScope.cell(label: String, value: String, onClick: () -> Unit, colorScheme: Var<Color>? = null) {
    div.consumer.unsafeCast<AppendScope>().button(onClick, modify(FlexRow, CellGrid.CellMod)) {
        colorScheme?.let { setStyle(ColorScheme(it)) }
        row(CellGrid.ContentMod) { labelContent(label, value) }
    }
}

/**
 * A cell showing [svg] in the color of [colorScheme], then any [label], then [value], that calls [onClick] when
 * clicked.
 */
fun CellGridScope.cell(svg: Svg, value: String, onClick: () -> Unit, label: String? = null, colorScheme: Var<Color>? = null) {
    div.consumer.unsafeCast<AppendScope>().button(onClick, modify(FlexRow, CellGrid.CellMod)) {
        colorScheme?.let { setStyle(ColorScheme(it)) }
        row(CellGrid.ContentMod) { iconContent(svg, value, label) }
    }
}
