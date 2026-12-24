package io.github.macisi.hyperheic.core

import io.github.macisi.hyperheic.model.ResolutionPreset
import kotlin.math.max
import kotlin.math.roundToInt

object ResolutionCalculator {
    const val DEFAULT_4K_LONG_EDGE = 4096
    const val MIN_CUSTOM_LONG_EDGE = 512
    const val MAX_CUSTOM_LONG_EDGE = 16384

    fun calculateTargetSize(
        srcWidth: Int,
        srcHeight: Int,
        preset: ResolutionPreset,
        customLongEdge: Int = DEFAULT_4K_LONG_EDGE
    ): Pair<Int, Int> {
        require(srcWidth > 0 && srcHeight > 0) { "Source dimensions must be positive: ${srcWidth}x$srcHeight" }

        val (rawW, rawH) = when (preset) {
            ResolutionPreset.ORIGINAL -> srcWidth to srcHeight
            ResolutionPreset.HALF_SCALE -> (srcWidth / 2.0).roundToInt() to (srcHeight / 2.0).roundToInt()
            ResolutionPreset.TARGET_4K -> scaleToMaxLongEdge(srcWidth, srcHeight, DEFAULT_4K_LONG_EDGE)
            ResolutionPreset.CUSTOM -> {
                val clamped = customLongEdge.coerceIn(MIN_CUSTOM_LONG_EDGE, MAX_CUSTOM_LONG_EDGE)
                scaleToMaxLongEdge(srcWidth, srcHeight, clamped)
            }
        }

        return snapToEven(rawW) to snapToEven(rawH)
    }

    private fun scaleToMaxLongEdge(srcWidth: Int, srcHeight: Int, maxLongEdge: Int): Pair<Int, Int> {
        val longEdge = max(srcWidth, srcHeight)
        if (longEdge <= maxLongEdge) {
            return srcWidth to srcHeight
        }
        val scale = maxLongEdge.toDouble() / longEdge.toDouble()
        return if (srcWidth >= srcHeight) {
            maxLongEdge to (srcHeight * scale).roundToInt()
        } else {
            (srcWidth * scale).roundToInt() to maxLongEdge
        }
    }

    private fun snapToEven(value: Int): Int {
        return (value and 1.inv()).coerceAtLeast(2)
    }
}
