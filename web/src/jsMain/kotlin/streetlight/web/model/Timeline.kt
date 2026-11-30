package streetlight.web.model

import kampfire.model.Tap
import kampfire.model.combine
import kampfire.model.storeOf
import kotlin.math.max
import kotlin.math.min

/**
 * A cursor on music that ends at each of [endSecondsState], and the [TimeWindow] of it that's shown. Moving the cursor
 * stops the [player].
 */
class Timeline(
    val endSecondsState: Tap<Double?>,
    private val player: MusicPlayer,
) {
    private val windowStore = storeOf(TimeWindow(0.0, DEFAULT_WINDOW_SECONDS))
    private val cursorStore = storeOf(0.0)

    val windowState: Tap<TimeWindow> = windowStore
    val cursorSecondsState: Tap<Double> = cursorStore

    /** The length of the whole timeline: the music, or the window when it reaches past it. */
    val totalSecondsState: Tap<Double> = windowState.combine(endSecondsState) { window, endSeconds ->
        maxOf(window.endSeconds, endSeconds ?: 0.0, DEFAULT_WINDOW_SECONDS)
    }

    /** Where the cursor falls across the window, from 0 at its start to 1 at its end. */
    val cursorRatioState: Tap<Double> = cursorSecondsState.combine(windowState) { cursor, window ->
        window.toRatio(cursor)
    }

    /** Moves the cursor to [seconds], within the timeline, stopping playback. */
    fun moveCursor(seconds: Double) {
        player.stop()
        follow(seconds.coerceIn(0.0, totalSecondsState.now))
    }

    /** Moves the window to start at [seconds], keeping it within the music. */
    fun moveWindow(seconds: Double) {
        val lastStart = max((endSecondsState.now ?: 0.0) - windowState.now.spanSeconds, 0.0)
        windowStore.set(windowState.now.copy(startSeconds = min(max(seconds, 0.0), lastStart)))
    }

    /** Sets the length of the window to [spanSeconds], keeping its start. */
    fun resizeWindow(spanSeconds: Double) {
        windowStore.set(windowState.now.resize(spanSeconds, totalSecondsState.now))
    }

    /** Moves the cursor to [seconds] as playback does, and the window with it when the cursor leaves it. */
    fun follow(seconds: Double) {
        cursorStore.set(seconds)
        val window = windowState.now.follow(seconds)
        if (window != windowState.now) windowStore.set(window)
    }
}

private const val DEFAULT_WINDOW_SECONDS = 10.0
