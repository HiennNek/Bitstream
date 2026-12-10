package dev.hien.bitstream.core.designsystem

import kotlin.math.atan2
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * The actual dominant color, not just its hue. This is the seed for the
 * Material TonalSpot scheme: hue alone cannot express the chroma and tone that
 * material-color-utilities needs to derive a full palette.
 */
fun dominantArtworkColor(argbPixels: IntArray): Int? {
    val bins = accumulateHueBins(argbPixels)
    val best = bins.bestBin() ?: return null

    var weight = 0f
    var red = 0f
    var green = 0f
    var blue = 0f
    for (offset in -1..1) {
        val index = Math.floorMod(best + offset, HUE_BINS)
        weight += bins.weight[index]
        red += bins.red[index]
        green += bins.green[index]
        blue += bins.blue[index]
    }
    if (weight <= 0f) return null
    return argb(red / weight, green / weight, blue / weight)
}

private class HueBins {
    val weight = FloatArray(HUE_BINS)

    // Linear-light channel sums, so averaging happens in the same space the
    // OKLab weights are computed in.
    val red = FloatArray(HUE_BINS)
    val green = FloatArray(HUE_BINS)
    val blue = FloatArray(HUE_BINS)

    /** The heaviest hue bin, or null when every pixel read as grey. */
    fun bestBin(): Int? {
        val best = weight.indices.maxByOrNull { weight[it] } ?: return null
        return best.takeIf { weight[it] > 0f }
    }
}

private fun accumulateHueBins(argbPixels: IntArray): HueBins {
    val bins = HueBins()
    for (argb in argbPixels) {
        if (argb ushr 24 < OPAQUE) continue
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        // sRGB -> linear-light (the OKLab transform's first step).
        val lr = srgbToLinear(r)
        val lg = srgbToLinear(g)
        val lb = srgbToLinear(b)
        val l = 0.4122214708f * lr + 0.5363325363f * lg + 0.0514459929f * lb
        val m = 0.2119034982f * lr + 0.6806995451f * lg + 0.1073969566f * lb
        val s = 0.0883024619f * lr + 0.2817188376f * lg + 0.6299787005f * lb
        val lPrime = cbrt(l)
        val mPrime = cbrt(m)
        val sPrime = cbrt(s)
        val bigA = 1.9779984951f * lPrime - 2.428592205f * mPrime + 0.4505937099f * sPrime
        val bigB = 0.0259040371f * lPrime + 0.7827717662f * mPrime - 0.808675766f * sPrime
        val chroma = kotlin.math.sqrt(bigA * bigA + bigB * bigB)
        // Grey/monochrome pixels: chroma below threshold carries no hue signal.
        if (chroma < MIN_CHROMA || lPrime <= 0f) continue

        var hueDegrees = Math.toDegrees(atan2(bigB.toDouble(), bigA.toDouble())).toFloat()
        if (hueDegrees < 0f) hueDegrees += 360f
        val weight = chroma * chroma * lPrime
        val bin = (hueDegrees / BIN_DEGREES).toInt().coerceIn(0, HUE_BINS - 1)
        bins.weight[bin] += weight
        bins.red[bin] += lr * weight
        bins.green[bin] += lg * weight
        bins.blue[bin] += lb * weight
    }
    return bins
}

/** sRGB 0..255 channel to linear light. */
private fun srgbToLinear(channel: Int): Float {
    val value = channel / 255f
    return if (value <= 0.04045f) value / 12.92f else Math.pow(value.toDouble(), 2.4).toFloat()
}

/** Linear-light channel back to an opaque sRGB ARGB int. */
private fun argb(linearRed: Float, linearGreen: Float, linearBlue: Float): Int =
    (0xFF shl 24) or
        (linearToSrgb(linearRed) shl 16) or
        (linearToSrgb(linearGreen) shl 8) or
        linearToSrgb(linearBlue)

private fun linearToSrgb(linear: Float): Int {
    val value = linear.coerceIn(0f, 1f)
    val encoded = if (value <= 0.0031308f) {
        12.92f * value
    } else {
        (1.055f * Math.pow(value.toDouble(), 1.0 / 2.4) - 0.055).toFloat()
    }
    return (encoded * 255f).roundToInt().coerceIn(0, 255)
}

private fun cbrt(value: Float): Float = Math.cbrt(value.toDouble()).toFloat()

private const val HUE_BINS = 36
private const val BIN_DEGREES = 10f
private const val OPAQUE = 0x80

/** OKLCH chroma under which a pixel reads as grey. */
private const val MIN_CHROMA = 0.02f