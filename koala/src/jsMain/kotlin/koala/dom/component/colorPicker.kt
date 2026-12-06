package koala.dom.component

import koala.modifier.*
import kampfire.model.MutableTap
import kotlinx.html.InputType
import kotlinx.html.js.input
import kotlinx.html.js.onInputFunction
import web.html.HTMLButtonElement
import web.html.HTMLInputElement
import koala.dom.ViewScope
import koala.dom.asWeb
import koala.dom.launchEffect
import kotlinx.css.Color

/** A button labeled [text], filled with the color of [colorState], that opens the browser's color picker. */
fun ViewScope.colorPicker(
    text: String,
    colorState: MutableTap<Rgb>,
    mod: Modifier? = null,
) {
    var currentColor: Rgb? = null
    lateinit var inputElement: HTMLInputElement
    lateinit var buttonElement: HTMLButtonElement

    fun display(color: Rgb) {
        if (currentColor == color) return
        currentColor = color
        val hex = color.toHex()
        inputElement.value = hex
        buttonElement.setStyle(Css.BackgroundColor.of(Color(hex)))
    }

    box(modify(mod, BorderRadius25, MoonShadow)) {
        inputElement = input {
            addModifiers(Opacity0)

            type = InputType.color

            onInputFunction = {
                val newColor = rgbOfOrNull((it.target as HTMLInputElement).value)
                if (newColor != null && newColor != currentColor) {
                    colorState.set(newColor)
                    display(newColor)
                }
            }
        }.asWeb()
        buttonElement = button(text, { inputElement.click() }, FillButton)
    }

    display(colorState.now)

    launchEffect(::colorPicker) {
        colorState.flow.collect { value ->
            display(value)
        }
    }
}