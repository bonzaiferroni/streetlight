package streetlight.web.utility

import kotlin.math.roundToInt

/** These seconds as minutes, seconds and tenths, as `1:04.2`. */
fun Double.toDurationText(): String {
    val tenths = (this * 10).roundToInt()
    val seconds = tenths / 10 % 60
    return "${tenths / 600}:${seconds.toString().padStart(2, '0')}.${tenths % 10}"
}
