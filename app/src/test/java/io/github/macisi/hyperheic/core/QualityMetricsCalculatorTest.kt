package io.github.macisi.hyperheic.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QualityMetricsCalculatorTest {

    @Test
    fun identicalImagesYieldMaxPsnrAndUnitSsim() {
        val w = 16
        val h = 16
        val pixels = IntArray(w * h) { idx ->
            val v = (idx * 17) and 0xFF
            (0xFF shl 24) or (v shl 16) or (((v + 40) and 0xFF) shl 8) or ((v + 90) and 0xFF)
        }
        val metrics = QualityMetricsCalculator.computeFromPixels(pixels, pixels.copyOf(), w, h)
        assertEquals(99.9, metrics.psnrDb, 0.01)
        assertEquals(1.0, metrics.ssim, 0.0001)
        assertEquals(QualityTier.NEAR_LOSSLESS, metrics.tier)
    }

    @Test
    fun metricsDegradeMonotonicallyWithStrongerNoise() {
        val w = 32
        val h = 32
        val base = IntArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            val r = (x * 8).coerceIn(0, 255)
            val g = (y * 8).coerceIn(0, 255)
            val b = ((x + y) * 4).coerceIn(0, 255)
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        val slightNoise = IntArray(w * h) { idx ->
            val p = base[idx]
            val delta = if (idx % 2 == 0) 2 else -2
            val r = (((p ushr 16) and 0xFF) + delta).coerceIn(0, 255)
            val g = (((p ushr 8) and 0xFF) + delta).coerceIn(0, 255)
            val b = ((p and 0xFF) + delta).coerceIn(0, 255)
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        val heavyNoise = IntArray(w * h) { idx ->
            val p = base[idx]
            val delta = if (idx % 2 == 0) 36 else -36
            val r = (((p ushr 16) and 0xFF) + delta).coerceIn(0, 255)
            val g = (((p ushr 8) and 0xFF) + delta).coerceIn(0, 255)
            val b = ((p and 0xFF) + delta).coerceIn(0, 255)
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }

        val mSlight = QualityMetricsCalculator.computeFromPixels(base, slightNoise, w, h)
        val mHeavy = QualityMetricsCalculator.computeFromPixels(base, heavyNoise, w, h)

        assertTrue(mSlight.psnrDb > 38.0)
        assertTrue(mSlight.ssim > 0.96)
        assertTrue(mHeavy.psnrDb < mSlight.psnrDb)
        assertTrue(mHeavy.ssim < mSlight.ssim)
    }

    @Test
    fun handlesSmallImagesBelowBlockSizeSafely() {
        val pixels = IntArray(16) { 0xFF808080.toInt() }
        val metrics = QualityMetricsCalculator.computeFromPixels(pixels, pixels, 4, 4)
        assertEquals(99.9, metrics.psnrDb, 0.01)
        assertEquals(1.0, metrics.ssim, 0.0001)
    }
}
