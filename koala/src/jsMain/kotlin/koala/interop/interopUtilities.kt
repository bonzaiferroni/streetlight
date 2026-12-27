package koala.interop

import koala.dom.getElementOrNullById
import koala.dom.viewTransition
import koala.markdown.MarkdownStyle
import koala.modifier.PrestoType
import koala.modifier.className
import web.cssom.ClassName
import web.dom.document
import web.html.HTMLElement
import web.navigator.navigator
import web.scroll.ScrollBehavior
import web.scroll.ScrollIntoViewOptions
import web.scroll.smooth
import web.storage.localStorage
import web.timers.setTimeout

/** The Kotlin functions Koala exposes to markup, added to `globalThis` at startup. */
val interopUtilities = listOf(
    KtFunction(KoalaFun.ScrollToId, ::scrollToId),
    KtFunction(KoalaFun.toggleRootModifier, ::toggleRootModifier),
    KtFunction(KoalaFun.toggleRootModifierWithTransition, ::toggleRootModifierWithTransition),
    KtFunction(KoalaFun.applyRootSwitch, ::applyRootSwitch),
    KtFunction(KoalaFun.applyRootSwitchWithTransition, ::applyRootSwitchWithTransition),
    KtFunction(KoalaFun.copyCode, ::copyCode),
)

/** Scrolls smoothly to the element with [id]. */
fun scrollToId(id: String) = document.getElementOrNullById(id)?.scrollIntoView(ScrollIntoViewOptions(ScrollBehavior.smooth))

/** Copies the text of the code block that [button] belongs to, and marks the button as copied for two seconds. */
fun copyCode(button: HTMLElement) {
    val text = button.parentElement?.querySelector("code")?.textContent ?: return
    navigator.clipboard.writeTextAsync(text).then {
        val isCopied = MarkdownStyle.IsCopied.className
        button.classList.add(isCopied)
        setTimeout({ button.classList.remove(isCopied) }, 2000)
    }
}

/** Toggles the class [mod] on the root element and stores whether it is on in `localStorage`. */
fun toggleRootModifier(mod: String) {
    val classes = document.documentElement.classList
    classes.toggle(ClassName(mod))
    localStorage.setItem(mod, classes.contains(ClassName(mod)).toString())
}

/** Sets whether the class [mod] is on the root element, and stores it in `localStorage`. */
fun setRootModifier(mod: String, isOn: Boolean) {
    document.documentElement.classList.toggle(ClassName(mod), isOn)
    localStorage.setItem(mod, isOn.toString())
}

/** Sets the root element's inline style to [cssText] and stores it in `localStorage` under [key]. */
fun applyRootStyle(key: String, cssText: String) {
    document.documentElement.style.cssText = cssText
    localStorage.setItem(key, cssText)
}

/** Sets the root setting [name] to [value] on the root element and in `localStorage`. */
fun applyRootSwitch(name: String, value: String) {
    document.documentElement.setAttribute(name, value)
    localStorage.setItem(name, value)
}

/** [toggleRootModifier] inside a view transition of type [PrestoType.Root]. */
fun toggleRootModifierWithTransition(mod: String) = transitionRoot { toggleRootModifier(mod) }

/** [applyRootSwitch] inside a view transition of type [PrestoType.Root]. */
fun applyRootSwitchWithTransition(name: String, value: String) = transitionRoot { applyRootSwitch(name, value) }

/** Runs [update], a change to the root, inside a view transition of type [PrestoType.Root]. */
private fun transitionRoot(update: () -> Unit) {
    document.viewTransition(setOf(PrestoType.Root), updateCallback = update)
}