package koala.dom.component

import kampfire.model.Tap
import koala.Svg
import koala.component.OrbStyle
import koala.dom.ViewScope
import koala.dom.launchEffect
import koala.modifier.*
import web.html.HTMLButtonElement

/**
 * A round button around the icon [svg] at [size], named [ariaLabel] for a screen reader, calling [onClick] when clicked, or disabled without it. With [level],
 * from 0 to 1, it shows in the accent, its ring following the level.
 */
fun ViewScope.orbButton(
    svg: Svg,
    ariaLabel: String,
    onClick: (() -> Unit)?,
    size: OrbSize = OrbSize.Large,
    level: Tap<Float>? = null,
    mod: Modifier? = null,
): HTMLButtonElement {
    val sizeMod = when (size) {
        OrbSize.Large -> OrbStyle.Large
        OrbSize.Small -> OrbStyle.Small
        OrbSize.Tiny -> OrbStyle.Tiny
    }
    val element = button(onClick, modify(AriaLabel(ariaLabel), OrbStyle.Orb, sizeMod, OrbStyle.Live.takeIf { level != null }, mod)) {
        icon(svg, null)
        disabled = onClick == null
    }
    level?.let {
        launchEffect("orbButton > level") {
            it.flow.collect { value -> element.style.setProperty(OrbStyle.LevelVar, value.toString()) }
        }
    }
    return element
}

enum class OrbSize { Large, Small, Tiny }
