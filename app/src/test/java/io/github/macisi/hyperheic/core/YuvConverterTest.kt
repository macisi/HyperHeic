package io.github.macisi.hyperheic.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

class YuvConverterTest {

    @Test
    fun blackAndWhiteUseFullRangeZeroTo255() {
        val w = 4
        val h = 4
        val black = IntArray(w * h) { 0xFF000000.toInt() }
        val white = IntArray(w * h) { 0xFFFFFFFF.toInt() }

        val yuvBlack = YuvConverter.argbToFullRangeI420(black, w, h)
        val yuvWhite = YuvConverter.argbToFullRangeI420(white, w, h)

        assertEquals(w * h * 3 / 2, yuvBlack.size)
        assertEquals(w * h * 3 / 2, yuvWhite.size)

        // Full-range black must be Y=0 (NOT TV limited 16)
        assertEquals(0, yuvBlack[0].toInt() and 0xFF)
        assertEquals(128, yuvBlack[w * h].toInt() and 0xFF)
        assertEquals(128, yuvBlack[w * h + (w * h) / 4].toInt() and 0xFF)

        // Full-range white must be Y=255 (NOT TV limited 235)
        assertEquals(255, yuvWhite[0].toInt() and 0xFF)
        assertEquals(128, yuvWhite[w * h].toInt() and 0xFF)
        assertEquals(128, yuvWhite[w * h + (w * h) / 4].toInt() and 0xFF)
    }

    @Test
    fun primaryColorsRoundTripWithinOneStep() {
        val primaries = listOf(
            Triple(255, 0, 0),
            Triple(0, 255, 0),
            Triple(0, 0, 255),
            Triple(220, 145, 78)
        )
        val w = 4
        val h = 4
        for ((r, g, b) in primaries) {
            val color = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            val yuv = YuvConverter.argbToFullRangeI420(IntArray(w * h) { color }, w, h)

            val yVal = (yuv[0].toInt() and 0xFF).toDouble()
            val uVal = (yuv[w * h].toInt() and 0xFF).toDouble() - 128.0
            val vVal = (yuv[w * h + (w * h) / 4].toInt() and 0xFF).toDouble() - 128.0

            val recR = (yVal + 1.402 * vVal).roundToInt().coerceIn(0, 255)
            val recG = (yVal - 0.344136 * uVal - 0.714136 * vVal).roundToInt().coerceIn(0, 255)
            val recB = (yVal + 1.772 * uVal).roundToInt().coerceIn(0, 255)

            assertTrue("R mismatch for ($r,$g,$b): got $recR", abs(recR - r) <= 2)
            assertTrue("G mismatch for ($r,$g,$b): got $recG", abs(recG - g) <= 2)
            assertTrue("B mismatch for ($r,$g,$b): got $recB", abs(recB - b) <= 2)
        }
    }

    @Test
    fun rgbaBytesMatchArgbByteForByte() {
        val w = 4
        val h = 4
        val argb = IntArray(w * h) { idx ->
            val r = (idx * 13) and 0xFF
            val g = (idx * 29 + 50) and 0xFF
            val b = (idx * 41 + 120) and 0xFF
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        val rgba = ByteArray(w * h * 4)
        for (i in argb.indices) {
            rgba[i * 4] = ((argb[i] ushr 16) and 0xFF).toByte()
            rgba[i * 4 + 1] = ((argb[i] ushr 8) and 0xFF).toByte()
            rgba[i * 4 + 2] = (argb[i] and 0xFF).toByte()
            rgba[i * 4 + 3] = ((argb[i] ushr 24) and 0xFF).toByte()
        }
        assertArrayEquals(
            YuvConverter.argbToFullRangeI420(argb, w, h),
            YuvConverter.rgbaBytesToFullRangeI420(rgba, w, h)
        )
    }
}
