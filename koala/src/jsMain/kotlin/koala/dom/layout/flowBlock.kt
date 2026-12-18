package koala.dom.layout

import koala.modifier.Magic
import koala.modifier.MagicStyle
import koala.modifier.Reveal
import koala.modifier.Transitioner
import koala.modifier.Transitioning
import koala.modifier.addModifiers
import koala.modifier.modify
import kampfire.model.Tap
import koala.modifier.Modifier
import koala.modifier.contains
import koala.modifier.unmodify
import koala.modifier.unmodifyAfterFrame
import kampfire.utils.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.html.DIV
import kotlinx.html.js.div
import web.html.HTMLDivElement
import kotlin.time.Duration.Companion.milliseconds
import koala.dom.View
import koala.dom.ViewScope
import koala.dom.asWeb
import koala.dom.mountChildView
import koala.dom.viewTransition
import koala.layout.FlowBlockStyle

/**
 * Renders [block] as a child view for each value of [flow], starting with [initialValue].
 *
 * The previous child view is disposed before the next is built. With [Magic] in [mod], the change is animated.
 * With [Transitioner] in [mod], each change runs inside a view transition instead, and [Magic] is ignored. The new
 * view fades in while the page around it holds still.
 */
fun <Value> ViewScope.flowBlock(
    initialValue: Value,
    flow: Flow<Value>,
    mod: Modifier? = null,
    name: String = "flowBlock",
    config: (DIV.() -> Unit)? = null,
    onTransition: ((Value) -> Unit)? = null,
    block: ViewScope.(Value) -> Unit
): HTMLDivElement {
    val isMagic = mod?.contains(Magic) ?: false
    val isTransitioner = mod?.contains(Transitioner) ?: false
    val element = div {
        addModifiers(mod, FlowBlockStyle.Class)
        config?.invoke(this)
    }.asWeb()

    var view: View? = null
    var launchJob: Job? = null
    // the changes in flight as view transitions, the new view fading in until the last one ends
    var crossings = 0

    fun mountView(value: Value) {
        view = this@flowBlock.mountChildView(name, element) {
            block(value)
        }
        if (isMagic) {
            element.modify(Reveal)
        }
    }

    fun tryMountView(value: Value) {
        try {
            mountView(value)
            onTransition?.invoke(value)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            scope.launch("$name > mountView") { throw e }
        }
    }

    tryMountView(initialValue)

    launchEffect("$name > launchEffect") {
        var isFirstEmission = true
        flow.collect { value ->
            val isReplay = isFirstEmission && value == initialValue && view != null
            isFirstEmission = false
            if (isReplay) return@collect

            if (isTransitioner) {
                crossings++
                // the whole document, as a view may fly elements to places outside this block
                this@flowBlock.viewTransition(null) {
                    view?.dispose()
                    element.modify(FlowBlockStyle.Crossing)
                    tryMountView(value)
                }.finished.then {
                    if (--crossings == 0) element.unmodify(FlowBlockStyle.Crossing)
                    null
                }
                return@collect
            }

            view?.dispose()
            if (isMagic) {
                val interval = MagicStyle.Interval.milliseconds
                launchJob?.cancel()
                launchJob = launch("$name > transition") {
                    if (view != null) {
                        element.modify(Transitioning).unmodifyAfterFrame(Reveal)
                        delay(interval)
                    }
                    tryMountView(value)
                    delay(interval)
                    element.unmodify(Transitioning)
                }
            } else {
                tryMountView(value)
            }
        }
    }

    return element
}

/**
 * Renders [block] as a child view for each value of [tap], rebuilding when it changes.
 *
 * The previous child view is disposed before the next is built. With [Magic] in [mod], the change is animated.
 * With [Transitioner] in [mod], each change runs inside a view transition instead, and [Magic] is ignored.
 */
fun <Value> ViewScope.flowBlock(
    tap: Tap<Value>,
    mod: Modifier? = null,
    name: String = "flowBlock",
    config: (DIV.() -> Unit)? = null,
    onTransition: ((Value) -> Unit)? = null,
    block: ViewScope.(Value) -> Unit
) = flowBlock(
    initialValue = tap.now,
    flow = tap.flow,
    mod = mod,
    name = name,
    config = config,
    onTransition = onTransition,
    block = block
)

