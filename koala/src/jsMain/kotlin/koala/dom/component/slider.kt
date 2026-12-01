package koala.dom.component

import kampfire.model.MutableTap
import kampfire.model.Tap
import kampfire.model.storeOf
import koala.Svg
import koala.dom.ViewScope
import koala.modifier.*
import kotlinx.html.INPUT
import kotlinx.html.InputType
import kotlinx.html.js.input
import kotlinx.html.js.onInputFunction
import org.w3c.dom.HTMLInputElement

/** A range input bound to [state], its bounds following [rangeState], moving by [step]. */
fun ViewScope.slider(
    state: MutableTap<Int>,
    rangeState: Tap<IntRange>,
    step: Int = 1,
    mod: Modifier? = null,
    config: INPUT.() -> Unit = { }
): HTMLInputElement {
    var currentValue = state.now

    val inputElement = input {
        addModifiers(mod)
        config()

        type = InputType.range
        this.step = step.toString()

        onInputFunction = {
            (it.target as HTMLInputElement).value.toIntOrNull()?.let { newValue ->
                if (newValue != currentValue) {
                    currentValue = newValue
                    state.set(newValue)
                }
            }
        }
    }

    fun display(value: Int) {
        if (value == currentValue) return
        currentValue = value
        inputElement.value = value.toString()
    }

    // the value set again after the bounds, which the browser clamps it to
    fun bound(range: IntRange) {
        inputElement.min = range.first.toString()
        inputElement.max = range.last.toString()
        inputElement.value = currentValue.toString()
    }

    bound(rangeState.now)

    launchEffect("slider") {
        state.flow.collect { display(it) }
    }
    launchEffect("sliderRange") {
        rangeState.flow.collect { bound(it) }
    }
    return inputElement
}

/** A range input bound to [state] within [range], moving by [step]. */
fun ViewScope.slider(
    state: MutableTap<Int>,
    range: IntRange = (0..100),
    step: Int = range.step,
    mod: Modifier? = null,
    config: INPUT.() -> Unit = { }
) = slider(state, storeOf(range), step, mod, config)

/** A [slider] bound to [state] within [range], after [icon]. */
fun ViewScope.slider(
    icon: Svg,
    state: MutableTap<Int>,
    range: IntRange = (0..100),
    step: Int = range.step,
    mod: Modifier? = null,
    config: INPUT.() -> Unit = { }
) = row(modify(mod, AlignItemsCenter)) {
    icon(icon, SmallIconHeight)
    slider(state, range, step, Flex1, config)
}
