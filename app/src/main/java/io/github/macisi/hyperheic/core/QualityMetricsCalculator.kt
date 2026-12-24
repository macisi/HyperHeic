package io.github.macisi.hyperheic.core

import android.graphics.Bitmap
import androidx.core.graphics.scale
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.roundToInt

enum class QualityTier {
    NEAR_LOSSLESS,
    HIGH_FIDELITY,
    BALANCED
}

data class QualityMetrics(
    val psnrDb: Double,
    val ssim: Double,
    val tier: QualityTier
)

/**
 * Pure-Kotlin perceptual quality metrics calculator computing BT.709 luminance
 * PSNR (dB) and 8x8 block SSIM directly on device.
 */
object QualityMetricsCalculator {
    private const val C1 = (0.01 * 255.0) * (0.01 * 255.0) // 6.5025
    private const val C2 = (0.03 * 255.0) * (0.03 * 255.0) // 58.5225
    private const val MAX_PSNR = 99.9

    fun computeFromPixels(
        origArgb: IntArray,
        compArgb: IntArray,
        width: Int,
        height: Int
    ): QualityMetrics {
        val count = width * height
        if (width <= 0 || height <= 0 || origArgb.size < count || compArgb.size < count) {
            return QualityMetrics(psnrDb = 0.0, ssim = 0.0, tier = QualityTier.BALANCED)
        }

        val y1 = DoubleArray(count)
        val y2 = DoubleArray(count)
        var sse = 0.0

        for (i in 0 until count) {
            val l1 = toLuma709(origArgb[i])
            val l2 = toLuma709(compArgb[i])
            y1[i] = l1
            y2[i] = l2
            val diff = l1 - l2
            sse += diff * diff
        }

        val mse = sse / count.toDouble()
        val psnr = if (mse <= 1e-9) {
            MAX_PSNR
        } else {
            (10.0 * log10((255.0 * 255.0) / mse)).coerceIn(0.0, MAX_PSNR)
        }

        val ssim = computeBlockSsim(y1, y2, width, height)
        val tier = when {
            ssim >= 0.975 -> QualityTier.NEAR_LOSSLESS
            ssim >= 0.945 -> QualityTier.HIGH_FIDELITY
            else -> QualityTier.BALANCED
        }
        return QualityMetrics(psnrDb = psnr, ssim = ssim, tier = tier)
    }

    fun computeFromBitmaps(
        original: Bitmap,
        converted: Bitmap,
        maxAnalysisEdge: Int = 512
    ): QualityMetrics {
        val srcW = converted.width.coerceAtLeast(1)
        val srcH = converted.height.coerceAtLeast(1)
        val longEdge = max(srcW, srcH)
        val scale = if (longEdge > maxAnalysisEdge) maxAnalysisEdge.toDouble() / longEdge else 1.0
        val evalW = (srcW * scale).roundToInt().coerceAtLeast(1)
        val evalH = (srcH * scale).roundToInt().coerceAtLeast(1)

        var origScaled: Bitmap? = null
        var compScaled: Bitmap? = null
        var origArgb: Bitmap? = null
        var compArgb: Bitmap? = null

        return try {
            origScaled = if (original.width != evalW || original.height != evalH) {
                original.scale(evalW, evalH)
            } else {
                original
            }
            compScaled = if (converted.width != evalW || converted.height != evalH) {
                converted.scale(evalW, evalH)
            } else {
                converted
            }

            origArgb = if (origScaled.config == Bitmap.Config.ARGB_8888) {
                origScaled
            } else {
                origScaled.copy(Bitmap.Config.ARGB_8888, false)
            }
            compArgb = if (compScaled.config == Bitmap.Config.ARGB_8888) {
                compScaled
            } else {
                compScaled.copy(Bitmap.Config.ARGB_8888, false)
            }

            val count = evalW * evalH
            val p1 = IntArray(count)
            val p2 = IntArray(count)
            origArgb.getPixels(p1, 0, evalW, 0, 0, evalW, evalH)
            compArgb.getPixels(p2, 0, evalW, 0, 0, evalW, evalH)

            computeFromPixels(p1, p2, evalW, evalH)
        } finally {
            if (origArgb != null && origArgb !== origScaled && origArgb !== original && !origArgb.isRecycled) {
                origArgb.recycle()
            }
            if (compArgb != null && compArgb !== compScaled && compArgb !== converted && !compArgb.isRecycled) {
                compArgb.recycle()
            }
            if (origScaled != null && origScaled !== original && !origScaled.isRecycled) {
                origScaled.recycle()
            }
            if (compScaled != null && compScaled !== converted && !compScaled.isRecycled) {
                compScaled.recycle()
            }
        }
    }

    private fun toLuma709(argb: Int): Double {
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun computeBlockSsim(y1: DoubleArray, y2: DoubleArray, width: Int, height: Int): Double {
        val block = 8
        val step = if (width >= block && height >= block) block else max(width, height)
        var ssimSum = 0.0
        var blockCount = 0

        var by = 0
        while (by < height) {
            val maxY = minOf(by + step, height)
            var bx = 0
            while (bx < width) {
                val maxX = minOf(bx + step, width)
                val n = ((maxY - by) * (maxX - bx)).toDouble()
                if (n > 0.0) {
                    var sum1 = 0.0
                    var sum2 = 0.0
                    for (row in by until maxY) {
                        val rowOff = row * width
                        for (col in bx until maxX) {
                            val idx = rowOff + col
                            sum1 += y1[idx]
                            sum2 += y2[idx]
                        }
                    }
                    val mu1 = sum1 / n
                    val mu2 = sum2 / n

                    var var1Sum = 0.0
                    var var2Sum = 0.0
                    var covSum = 0.0
                    for (row in by until maxY) {
                        val rowOff = row * width
                        for (col in bx until maxX) {
                            val idx = rowOff + col
                            val d1 = y1[idx] - mu1
                            val d2 = y2[idx] - mu2
                            var1Sum += d1 * d1
                            var2Sum += d2 * d2
                            covSum += d1 * d2
                        }
                    }
                    val sigma1Sq = var1Sum / n
                    val sigma2Sq = var2Sum / n
                    val sigma12 = covSum / n

                    val numerator = (2.0 * mu1 * mu2 + C1) * (2.0 * sigma12 + C2)
                    val denominator = (mu1 * mu1 + mu2 * mu2 + C1) * (sigma1Sq + sigma2Sq + C2)
                    val blockSsim = if (denominator > 0.0) numerator / denominator else 1.0
                    ssimSum += blockSsim.coerceIn(0.0, 1.0)
                    blockCount++
                }
                bx += step
            }
            by += step
        }

        return if (blockCount > 0) (ssimSum / blockCount).coerceIn(0.0, 1.0) else 1.0
    }
}
