package koala.dom

import js.array.ReadonlyArray
import js.objects.unsafeJso
import web.animations.Keyframe

/** The keyframes that slide an element from [dx] and [dy] pixels away back to its place. */
internal fun slideFrom(dx: Double, dy: Double): ReadonlyArray<Keyframe> {
    val from = unsafeJso<Keyframe> { easing = "ease-out" }
    from.asDynamic().transform = "translate(${dx}px, ${dy}px)"
    val to = unsafeJso<Keyframe>()
    to.asDynamic().transform = "none"
    return arrayOf(from, to).unsafeCast<ReadonlyArray<Keyframe>>()
}
