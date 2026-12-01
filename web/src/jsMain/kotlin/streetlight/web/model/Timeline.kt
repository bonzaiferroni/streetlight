package streetlight.web.model

import kampfire.model.MutableTap
import kampfire.model.Tap
import kampfire.model.combine
import kampfire.model.storeOf
import kotlin.math.max
import kotlin.math.min

/**
 * The [TimeWindow] shown of music that ends at each of [endSecondsState], opening [initialSpanSeconds] long, and the
 * place of its owner's [cursorState] on it, none without one. Moving the cursor stops the [player]. While
 * [isLockedState] holds, neither the cursor nor the window can be moved but by playback.
 */
class Timeline(
    val endSecondsState: Tap<Double?>,
    private val player: MusicPlayer,
    private val cursorState: MutableTap<Double>? = null,
    val isLockedState: Tap<Boolean> = storeOf(false),
    initialSpanSeconds: Double = DEFAULT_WINDOW_SECONDS,
) {
    private val windowStore = storeOf(TimeWindow(0.0, initialSpanSeconds))

    val windowState: Tap<TimeWindow> = windowStore

    /** The cursor's place on the music, `null` without a cursor. */
    val cursorSecondsState: Tap<Double>? = cursorState

    /** The length of the whole timeline: the music, or the window when it reaches past it. */
    val totalSecondsState: Tap<Double> = windowState.combine(endSecondsState) { window, endSeconds ->
        maxOf(window.endSeconds, endSeconds ?: 0.0, DEFAULT_WINDOW_SECONDS)
    }

    /** Where the cursor falls across the window, from 0 at its start to 1 at its end, `null` without a cursor. */
    val cursorRatioState: Tap<Double>? = cursorState?.combine(windowState) { cursor, window -> window.toRatio(cursor) }

    /** Moves the cursor to [seconds], within the timeline, stopping playback. */
    fun moveCursor(seconds: Double) {
        if (isLockedState.now || cursorState == null) return
        player.stop()
        follow(seconds.coerceIn(0.0, totalSecondsState.now))
    }

    /** Moves the window to start at [seconds], keeping it within the music. */
    fun moveWindow(seconds: Double) {
        if (isLockedState.now) return
        val lastStart = max((endSecondsState.now ?: 0.0) - windowState.now.spanSeconds, 0.0)
        windowStore.set(windowState.now.copy(startSeconds = min(max(seconds, 0.0), lastStart)))
    }

    /** Sets the length of the window to [spanSeconds], keeping its start. */
    fun resizeWindow(spanSeconds: Double) {
        if (isLockedState.now) return
        windowStore.set(windowState.now.resize(spanSeconds, totalSecondsState.now))
    }

    /** Moves the cursor to [seconds] as playback does, and the window with it when the cursor leaves it. */
    fun follow(seconds: Double) {
        cursorState?.set(seconds)
        val window = windowState.now.follow(seconds)
        if (window != windowState.now) windowStore.set(window)
    }

    /**
     * Moves the cursor to [seconds] as playback does, the window sliding with it to keep it [SCROLL_SHARE] of the way in.
     */
    fun scroll(seconds: Double) {
        cursorState?.set(seconds)
        windowStore.set(windowState.now.copy(startSeconds = seconds - windowState.now.spanSeconds * SCROLL_SHARE))
    }
}

private const val DEFAULT_WINDOW_SECONDS = 10.0
private const val SCROLL_SHARE = 0.25
