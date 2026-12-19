package streetlight.web.component

import koala.SvgFile
import koala.modifier.*
import koala.component.IconStyle
import koala.component.icon
import kotlinx.html.DIV
import kotlinx.html.FlowContent

/** A spinning icon that shows work in progress. */
fun FlowContent.workSignal(
    mod: Modifier? = null,
    config: DIV.() -> Unit = { }
) {
    icon(SvgFile.CircleLoop, modify(mod, IconStyle.Signal), config)
}

object WorkSignalStyle {
    val AbsolutePositioned = modify(PositionAbsolute, IconSize(5), Margin1, PrimaryFg, FadeIn)
}