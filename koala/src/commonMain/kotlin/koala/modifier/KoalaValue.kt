package koala.modifier

import kotlinx.css.px

/** The values shared across stylesheets that hold steady with the theme and sky, read in a stylesheet as `${KoalaValue.X}`. */
object KoalaValue {
    val StrongBlur = Blur(10.px)
    val StrongerBlur = Blur(18.px)
}
