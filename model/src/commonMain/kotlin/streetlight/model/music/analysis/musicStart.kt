package streetlight.model.music.analysis

import kotlin.math.ceil
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The seconds into [samples] at [sampleRate] where the music starts, or `null` when they hold none. Music is heard
 * where some of the recording repeats at a pitch, or where its level ranges widely; silence and noise do neither. A
 * quiet opening is a lead, and the music starts where the level rises clear of it, reaching back while the moments
 * before still hold a pitch, so a soft intro is kept. A second is left before it, so its first notes are never cut.
 */
fun musicStartOf(samples: FloatArray, sampleRate: Int): Double? {
    val levels = bandLevelsOf(samples, sampleRate)
    val pitch = PitchReading(samples, sampleRate)
    if (!holdsMusic(levels, pitch)) return null

    val risen = risenSecondsOf(levels) ?: return 0.0
    return max(0.0, pitch.reachBack(risen) - LEAD_SECONDS)
}

/** Whether a recording of band [levels] and [pitch] holds music: its level ranges widely, or enough is pitched. */
private fun holdsMusic(levels: DoubleArray, pitch: PitchReading): Boolean {
    if (percentileOf(levels, 0.95) - percentileOf(levels, 0.10) >= MUSIC_RANGE_DB) return true
    val needed = ceil(MUSIC_PITCHED_SHARE * pitch.tickCount).toInt()
    return (0 until pitch.tickCount).asSequence().filter { pitch.isPitched(it) }.take(needed).count() == needed
}

/**
 * The seconds where [levels] first rises [RISE_DB] over the recording's opening and holds there for [RISE_SHARE] of
 * the second that follows, or `null` when the opening is no quieter than the recording, so there is no lead.
 */
private fun risenSecondsOf(levels: DoubleArray): Double? {
    val settle = (SETTLE_SECONDS / LEVEL_HOP_SECONDS).roundToInt()
    val window = (1 / LEVEL_HOP_SECONDS).roundToInt()
    if (levels.size < settle + window) return null
    val opening = percentileOf(levels.copyOfRange(settle, settle + window), 0.5)
    if (percentileOf(levels, 0.5) - opening < LEAD_GAP_DB) return null

    val risen = BooleanArray(levels.size) { it >= settle && levels[it] > opening + RISE_DB }
    var held = (0 until window).count { risen[it] }
    for (start in 0..levels.size - window) {
        if (start > 0) held += (if (risen[start + window - 1]) 1 else 0) - (if (risen[start - 1]) 1 else 0)
        if (held >= RISE_SHARE * window) return (start until levels.size).first { risen[it] } * LEVEL_HOP_SECONDS
    }
    return null
}

/**
 * The level in decibels of each [LEVEL_HOP_SECONDS] of [samples] at [sampleRate], from [BAND_LOW_HERTZ] to
 * [BAND_HIGH_HERTZ].
 */
private fun bandLevelsOf(samples: FloatArray, sampleRate: Int): DoubleArray {
    val size = powerOfTwoNear(LEVEL_WINDOW_SECONDS * sampleRate)
    val framing = Framing(frameSize = size, hopSize = (LEVEL_HOP_SECONDS * sampleRate).roundToInt(), fftSize = size)
    val bins = (BAND_LOW_HERTZ * size / sampleRate).roundToInt()..(BAND_HIGH_HERTZ * size / sampleRate).roundToInt()
    return magnitudeSpectraOf(samples, framing).map { spectrum ->
        10 * log10(bins.sumOf { spectrum[it] * spectrum[it] } + SILENT_POWER)
    }.toList().toDoubleArray()
}

/**
 * Whether each [TICK_SECONDS] of [samples] at [sampleRate] repeats at a pitch, by the dip of its cumulative mean
 * normalized difference (de Cheveigné and Kawahara's YIN) below [PITCHED_DIP] between [MAX_PITCH_HERTZ] and
 * [MIN_PITCH_HERTZ], read at about [PITCH_SAMPLE_RATE] and once per tick, when first asked.
 */
private class PitchReading(samples: FloatArray, sampleRate: Int) {
    private val factor = max(1, sampleRate / PITCH_SAMPLE_RATE)
    private val rate = sampleRate.toDouble() / factor
    private val signal = DoubleArray(samples.size / factor) { block ->
        var sum = 0.0
        for (index in block * factor until (block + 1) * factor) sum += samples[index]
        sum / factor
    }
    private val hop = (TICK_SECONDS * rate).roundToInt()
    private val shortestLag = (rate / MAX_PITCH_HERTZ).toInt()
    private val longestLag = (rate / MIN_PITCH_HERTZ).toInt()
    private val span = PITCH_FRAME + longestLag
    // past the frame, so the lags behind the head, which wrap around, land beyond the lags of a pitch
    private val fftSize = (span - 1).takeHighestOneBit() shl 1
    private val frameReal = DoubleArray(fftSize)
    private val frameImaginary = DoubleArray(fftSize)
    private val headReal = DoubleArray(fftSize)
    private val headImaginary = DoubleArray(fftSize)
    private val known = arrayOfNulls<Boolean>(max(0, (signal.size - span) / hop + 1))

    val tickCount get() = known.size

    fun isPitched(tick: Int) = known[tick] ?: (dipOf(tick * hop) < PITCHED_DIP).also { known[tick] = it }

    /** The earliest seconds back from [seconds] whose [WALK_SECONDS] before still hold a pitch. */
    fun reachBack(seconds: Double): Double {
        val reach = (WALK_SECONDS / TICK_SECONDS).roundToInt()
        var tick = min(tickCount, (seconds / TICK_SECONDS).toInt())
        while (tick > 0) {
            val window = max(0, tick - reach) until tick
            if (window.count { isPitched(it) } < WALK_PITCHED_SHARE * window.count()) break
            tick--
        }
        return min(seconds, tick * TICK_SECONDS)
    }

    /** The least cumulative mean normalized difference of the frame at [start], over the lags of a pitch. */
    private fun dipOf(start: Int): Double {
        for (index in 0 until fftSize) {
            frameReal[index] = if (index < span) signal[start + index] else 0.0
            headReal[index] = if (index < PITCH_FRAME) frameReal[index] else 0.0
            frameImaginary[index] = 0.0
            headImaginary[index] = 0.0
        }
        val headEnergy = (0 until PITCH_FRAME).sumOf { headReal[it] * headReal[it] }
        if (headEnergy < SILENT_POWER) return 1.0
        transformFourier(frameReal, frameImaginary)
        transformFourier(headReal, headImaginary)
        // the frame against the head at every lag: the spectrum of one times the conjugate of the other
        for (index in 0 until fftSize) {
            val real = frameReal[index] * headReal[index] + frameImaginary[index] * headImaginary[index]
            frameImaginary[index] = frameImaginary[index] * headReal[index] - frameReal[index] * headImaginary[index]
            frameReal[index] = real
        }
        transformFourier(frameReal, frameImaginary, inverse = true)

        var shiftedEnergy = headEnergy
        var differenceSum = 0.0
        var dip = 1.0
        for (lag in 1..longestLag) {
            val entering = signal[start + lag + PITCH_FRAME - 1]
            val leaving = signal[start + lag - 1]
            shiftedEnergy += entering * entering - leaving * leaving
            val difference = headEnergy + shiftedEnergy - 2 * frameReal[lag] / fftSize
            differenceSum += difference
            if (lag >= shortestLag && differenceSum > 0) dip = min(dip, difference * lag / differenceSum)
        }
        return dip
    }
}

/** The value [share] of the way through [values] in order, from 0 to 1. */
private fun percentileOf(values: DoubleArray, share: Double): Double {
    val sorted = values.sorted()
    return sorted[((sorted.size - 1) * share).roundToInt()]
}

/** The power of two nearest [count]. */
private fun powerOfTwoNear(count: Double): Int {
    val below = count.toInt().coerceAtLeast(1).takeHighestOneBit()
    return if (count - below < 2 * below - count) below else 2 * below
}

private const val LEAD_SECONDS = 1.0
private const val LEVEL_HOP_SECONDS = 0.01
private const val LEVEL_WINDOW_SECONDS = 0.05
private const val BAND_LOW_HERTZ = 150.0
private const val BAND_HIGH_HERTZ = 4000.0
private const val SILENT_POWER = 1e-12

// a recording holds music when its band level ranges this far from the 10th to the 95th percentile, or this share
// of its ticks is pitched; noise and a wrong mic do neither
private const val MUSIC_RANGE_DB = 6.0
private const val MUSIC_PITCHED_SHARE = 0.01

// the mic settles before the opening is read, and the opening is a lead when this far below the recording's median
private const val SETTLE_SECONDS = 0.5
private const val LEAD_GAP_DB = 12.0
private const val RISE_DB = 6.0
private const val RISE_SHARE = 0.25

// reaching back bridges the gaps between a soft intro's phrases; noise is never pitched, so it stops at a lead at once
private const val WALK_SECONDS = 4.0
private const val WALK_PITCHED_SHARE = 0.05

private const val TICK_SECONDS = 0.05
private const val PITCH_SAMPLE_RATE = 11025
private const val PITCH_FRAME = 1024
private const val MIN_PITCH_HERTZ = 70.0
private const val MAX_PITCH_HERTZ = 1000.0
private const val PITCHED_DIP = 0.3
