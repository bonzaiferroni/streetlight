package koala.component

import koala.modifier.*
import kotlinx.html.DIV
import kotlinx.html.FlowContent

/** A bar filled to [progress], from 0 to 1, in a flat fill of the primary color unless [barMod] gives its own. */
fun FlowContent.progressBar(
    progress: Float = 0f,
    mod: Modifier? = modify(Height(2), MinWidth(16)),
    barMod: Modifier? = null,
    config: DIV.() -> Unit = { },
) {
    div(mod) {
        config()
        setStyle(ProgressBarStyle.Progress.of(progress.coerceIn(0f, 1f)))
        div(modify(barMod, ProgressBarStyle.Indicator))
    }
}

object ProgressBarStyle {
    val Container = Class("progress-bar")
    val Indicator = Container.withBemElement("indicator")

    val Progress = Var<Number>("bar-progress")
}

// language="CSS"
val ProgressBarCss get() = with(ProgressBarStyle) { """
$Indicator {
    background-color: ${KoalaVar.PrimaryButtonBg};
    width: calc($Progress * 100%);
    height: 100%;
    transition: ${MagicStyle.Transition.Width};
}
""" }