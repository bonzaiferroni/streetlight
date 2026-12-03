package koala.dom.component

import koala.external.AxisLabelOption
import koala.external.AxisLineOption
import koala.external.AxisOption
import koala.external.AxisPointerLabelOption
import koala.external.AxisPointerOption
import koala.external.EChartsTheme
import koala.external.EmphasisOption
import koala.external.LineStyleOption
import koala.external.SplitLineOption
import koala.external.TextStyleOption
import koala.external.ThemeAxisOption
import koala.external.ThemeLegendOption
import koala.external.ThemeLineOption
import koala.external.ThemeTitleOption
import koala.external.ThemeTooltipOption
import koala.external.TimeLabelFormatter
import kotlinx.browser.document
import kotlinx.browser.window
import koala.modifier.TypographyStyle

/** Values and a theme that style ECharts charts with the app's CSS variables. */
object ChartUtility {
    val DefaultTimeAxis = AxisOption(
        type = "time",
        axisLabel = AxisLabelOption(formatter = TimeLabelFormatter(day = "{MMM} {d}"))
    )

    val LineColors = listOf(
        rgbVar("--rho-rgb"),
        rgbVar("--beta-rgb"),
        rgbVar("--gamma-rgb"),
    )

    /** The color of the line at [index], cycling through [LineColors]. */
    fun getLineColor(index: Int) = LineColors[index % LineColors.size]

    /** The value of the CSS variable [name] on the root element. */
    fun cssVar(name: String): String =
        window.getComputedStyle(document.documentElement!!)
            .getPropertyValue(name)
            .trim()

    fun rgb(value: String) = "rgb($value)"

    /** The CSS color of the RGB variable [cssVar]. */
    fun rgbVar(cssVar: String) = rgb(cssVar(cssVar))

    /** An ECharts theme built from the current CSS variables, so a chart follows the day or night theme. */
    fun buildTheme(): EChartsTheme {
        val ink = cssVar("--ink-fg")
        val muted = cssVar("--ink-dim")
        val grid = cssVar("--outline-mid-fg")
        val font = TypographyStyle.SansFamily


        val axis = ThemeAxisOption(
            axisLine = AxisLineOption(lineStyle = LineStyleOption(color = muted)),
            splitLine = SplitLineOption(lineStyle = LineStyleOption(color = grid)),
            minorSplitLine = SplitLineOption(lineStyle = LineStyleOption(color = grid))
        )

        return EChartsTheme(
            color = arrayOf(
                rgbVar("--rho-rgb"),
                rgbVar("--beta-rgb"),
                rgbVar("--gamma-rgb"),
            ),
            backgroundColor = "transparent",
            textStyle = TextStyleOption(color = ink, fontFamily = font),
            title = ThemeTitleOption(
                textStyle = TextStyleOption(color = ink, fontWeight = "600"),
                subtextStyle = TextStyleOption(color = muted)
            ),
            legend = ThemeLegendOption(textStyle = TextStyleOption(color = ink)),
            axisPointer = AxisPointerOption(
                lineStyle = LineStyleOption(color = muted),
                crossStyle = LineStyleOption(color = muted),
                label = AxisPointerLabelOption(color = ink)
            ),
            timeAxis = axis,
            valueAxis = axis,
            line = ThemeLineOption(
                symbol = "circle",
                emphasis = EmphasisOption(lineStyle = LineStyleOption(width = 3.0))
            ),
            tooltip = ThemeTooltipOption(
                backgroundColor = cssVar("--paper-bg"),
                borderColor = grid,
                borderWidth = 1.0,
                textStyle = TextStyleOption(color = ink, fontFamily = font)
            )
        )
    }
}

