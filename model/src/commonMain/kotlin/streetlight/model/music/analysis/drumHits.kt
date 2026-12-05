package streetlight.model.music.analysis

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/** The seconds a recording strikes its [kick], its [snare], and its [hiHat] or ride. */
class DrumHits(val kick: List<Double>, val snare: List<Double>, val hiHat: List<Double>)

/**
 * The [DrumHits] of [samples] at [sampleRate], by non-negative matrix factorization against fixed templates: each
 * frame's spectrum, folded into [BANDS] bands spaced by pitch, explained as a sum of a kick's, a snare's and a hi-hat's,
 * each drum struck where its share peaks or leaps above the half second around it. The templates are learned from
 * isolated hits in the Groove MIDI Dataset (Gillick and others, 2019, CC BY 4.0).
 */
fun drumHitsOf(samples: FloatArray, sampleRate: Int): DrumHits {
    val bands = bandsOf(DRUM_FRAMING.fftSize, sampleRate)
    val spectra = magnitudeSpectraOf(samples, DRUM_FRAMING).map { spectrum ->
        DoubleArray(BANDS) { band -> bands[band].sumOf { spectrum[it.bin] * it.weight } }
    }.toList()
    val timeline = DRUM_FRAMING.timelineOf(sampleRate)
    val shares = sharesOf(spectra)
    val hitsOf = { drum: Int, onRise: Boolean, spreads: Double ->
        val loudest = shares[drum].max().takeIf { it > 0 } ?: 1.0
        val curve = DoubleArray(shares[drum].size) { shares[drum][it] / loudest }
        val picked = if (!onRise) curve else DoubleArray(curve.size) { if (it == 0) 0.0 else max(0.0, curve[it] - curve[it - 1]) }
        peaksOf(picked, spreads, timeline).map { timeline.secondsOf(it) }
    }
    return DrumHits(
        kick = hitsOf(KICK, false, 1.0),
        snare = hitsOf(SNARE, true, 1.0),
        hiHat = hitsOf(HI_HAT, true, 0.5),
    )
}

/**
 * How much each drum's template takes of each frame of [spectra], by Lee and Seung's multiplicative updates of the
 * Kullback–Leibler divergence over [NMF_ROUNDS] rounds, the templates held fixed: one row a drum, one column a frame.
 */
private fun sharesOf(spectra: List<DoubleArray>): Array<DoubleArray> {
    val frames = spectra.size
    val shares = Array(TEMPLATES.size) { DoubleArray(frames) { 1.0 } }
    val weights = DoubleArray(TEMPLATES.size) { TEMPLATES[it].sum() }
    val ratios = DoubleArray(BANDS)
    repeat(NMF_ROUNDS) {
        for (frame in 0 until frames) {
            for (band in 0 until BANDS) {
                val modeled = TEMPLATES.indices.sumOf { TEMPLATES[it][band] * shares[it][frame] }
                ratios[band] = spectra[frame][band] / (modeled + EPSILON)
            }
            for (drum in TEMPLATES.indices) {
                val reach = (0 until BANDS).sumOf { TEMPLATES[drum][it] * ratios[it] }
                shares[drum][frame] *= reach / (weights[drum] + EPSILON)
            }
        }
    }
    return shares
}

/**
 * The frames where [curve] is the highest within [PEAK_SPREAD_FRAMES] either side and stands above the median of the
 * half second around it by [spreads] of the whole curve's spread.
 */
private fun peaksOf(curve: DoubleArray, spreads: Double, timeline: FrameTimeline): List<Int> {
    val mean = curve.average()
    val spread = sqrt(curve.sumOf { (it - mean) * (it - mean) } / curve.size)
    val window = max(3, (MEDIAN_SECONDS / timeline.hopSeconds).toInt())
    val medians = medianSmoothed(curve.map { doubleArrayOf(it) }, window).map { it[0] }
    return (1 until curve.size - 1).filter { frame ->
        val near = max(0, frame - PEAK_SPREAD_FRAMES)..min(curve.size - 1, frame + PEAK_SPREAD_FRAMES)
        near.all { curve[it] <= curve[frame] } && curve[frame] > medians[frame] + spreads * spread
    }
}

/** The [weight] a band gives the spectrum's [bin]. */
private class BandShare(val bin: Int, val weight: Double)

/**
 * [BANDS] bands from [LOW_HERTZ] to [HIGH_HERTZ], spaced evenly by pitch, as triangles over a spectrum of [fftSize] at
 * [sampleRate].
 */
private fun bandsOf(fftSize: Int, sampleRate: Int): List<List<BandShare>> {
    val ratio = (HIGH_HERTZ / LOW_HERTZ).pow(1.0 / (BANDS + 1))
    val edges = DoubleArray(BANDS + 2) { LOW_HERTZ * ratio.pow(it) }
    return (0 until BANDS).map { band ->
        (0 until fftSize / 2).mapNotNull { bin ->
            val hertz = bin.toDouble() * sampleRate / fftSize
            val rising = (hertz - edges[band]) / (edges[band + 1] - edges[band])
            val falling = (edges[band + 2] - hertz) / (edges[band + 2] - edges[band + 1])
            val weight = max(0.0, min(rising, falling))
            if (weight > 0) BandShare(bin, weight) else null
        }
    }
}

// about 10 ms between frames, short enough to place a hit
private val DRUM_FRAMING = Framing(frameSize = 2048, hopSize = 480, fftSize = 2048)

private const val BANDS = 96
private const val LOW_HERTZ = 30.0
private const val HIGH_HERTZ = 16000.0
private const val NMF_ROUNDS = 60
private const val EPSILON = 1e-9
private const val MEDIAN_SECONDS = 0.5
private const val PEAK_SPREAD_FRAMES = 3
private const val KICK = 0
private const val SNARE = 1
private const val HI_HAT = 2

private val KICK_TEMPLATE = doubleArrayOf(
    0.00000, 0.00000, 0.00000, 0.00000, 0.09435, 0.12885, 0.00000, 0.00000, 0.00000, 0.00000,
    0.01954, 0.10615, 0.00000, 0.00000, 0.00000, 0.03780, 0.01515, 0.00000, 0.01797, 0.04950,
    0.00000, 0.02438, 0.02962, 0.00201, 0.02936, 0.00000, 0.02071, 0.00238, 0.01046, 0.00454,
    0.00413, 0.00630, 0.00370, 0.00319, 0.00296, 0.00283, 0.00294, 0.00315, 0.00300, 0.00278,
    0.00321, 0.00298, 0.00253, 0.00338, 0.00249, 0.00209, 0.00252, 0.00351, 0.00279, 0.00316,
    0.00451, 0.00437, 0.00397, 0.00431, 0.00470, 0.00402, 0.00415, 0.00483, 0.00524, 0.00499,
    0.00548, 0.00497, 0.00564, 0.00611, 0.00669, 0.00847, 0.00768, 0.00623, 0.00650, 0.00674,
    0.00901, 0.00849, 0.00932, 0.00990, 0.00778, 0.00749, 0.00896, 0.01123, 0.00965, 0.00919,
    0.01101, 0.01095, 0.00977, 0.01107, 0.01006, 0.00983, 0.01049, 0.00963, 0.01012, 0.00908,
    0.00882, 0.00853, 0.00742, 0.00601, 0.00542, 0.00476,
)

private val SNARE_TEMPLATE = doubleArrayOf(
    0.00000, 0.00000, 0.00000, 0.00000, 0.00300, 0.00409, 0.00000, 0.00000, 0.00000, 0.00000,
    0.00150, 0.00814, 0.00000, 0.00000, 0.00000, 0.01057, 0.00424, 0.00000, 0.00368, 0.01015,
    0.00000, 0.00621, 0.00755, 0.00080, 0.01172, 0.00000, 0.01178, 0.00383, 0.01687, 0.02131,
    0.01960, 0.03204, 0.01372, 0.00855, 0.00514, 0.00402, 0.00547, 0.00759, 0.00759, 0.00715,
    0.00808, 0.00887, 0.00750, 0.00838, 0.01129, 0.01033, 0.00555, 0.00843, 0.00682, 0.00657,
    0.00793, 0.00737, 0.00711, 0.00754, 0.01133, 0.01293, 0.00990, 0.00785, 0.00650, 0.00686,
    0.00808, 0.00757, 0.00622, 0.01070, 0.01228, 0.01762, 0.01773, 0.01430, 0.01439, 0.01537,
    0.02139, 0.01695, 0.01914, 0.01905, 0.01634, 0.01538, 0.01758, 0.02212, 0.01911, 0.01900,
    0.02177, 0.02390, 0.02124, 0.02371, 0.02296, 0.02092, 0.02041, 0.01892, 0.01936, 0.01784,
    0.01848, 0.01690, 0.01366, 0.01064, 0.00876, 0.00675,
)

private val HI_HAT_TEMPLATE = doubleArrayOf(
    0.00000, 0.00000, 0.00000, 0.00000, 0.00353, 0.00482, 0.00000, 0.00000, 0.00000, 0.00000,
    0.00167, 0.00906, 0.00000, 0.00000, 0.00000, 0.00982, 0.00394, 0.00000, 0.00326, 0.00898,
    0.00000, 0.00591, 0.00718, 0.00078, 0.01142, 0.00000, 0.00791, 0.00069, 0.00303, 0.00135,
    0.00125, 0.00214, 0.00170, 0.00153, 0.00150, 0.00154, 0.00185, 0.00212, 0.00184, 0.00173,
    0.00201, 0.00288, 0.00304, 0.00343, 0.00245, 0.00227, 0.00304, 0.00467, 0.00243, 0.00192,
    0.00318, 0.00273, 0.00341, 0.00423, 0.00497, 0.00364, 0.00330, 0.00327, 0.00369, 0.00383,
    0.00409, 0.00348, 0.00290, 0.00406, 0.00614, 0.00989, 0.01026, 0.00715, 0.00739, 0.00803,
    0.00949, 0.00861, 0.01028, 0.01173, 0.00929, 0.01185, 0.01374, 0.01756, 0.01588, 0.01682,
    0.01944, 0.02121, 0.01935, 0.03055, 0.02994, 0.02794, 0.03778, 0.04310, 0.04831, 0.04933,
    0.05085, 0.05707, 0.05668, 0.05432, 0.05181, 0.04879,
)

// one template a drum, each summing to 1 over the bands
private val TEMPLATES = listOf(KICK_TEMPLATE, SNARE_TEMPLATE, HI_HAT_TEMPLATE)
