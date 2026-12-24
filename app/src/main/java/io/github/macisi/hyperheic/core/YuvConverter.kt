package io.github.macisi.hyperheic.core

import android.graphics.Bitmap
import android.graphics.ColorSpace
import java.nio.ByteBuffer

/**
 * Full-range BT.601 (ITU-T T.871 / JFIF, 0..255) ARGB/RGBA to tightly packed
 * I420 (YUV_420_888 planar: Y, then U, then V) converter matching the exact layout
 * expected by `androidx.heifwriter.EncoderBase.copyOneTileYUV`.
 *
 * IMPORTANT: Android's `Bitmap.getPixels()` silently converts wide-gamut (Display P3)
 * pixels into sRGB before returning ints. Always read raw color-space bytes either by
 * temporarily re-tagging a mutable bitmap to `SRGB` or via `copyPixelsToBuffer`.
 */
object YuvConverter {

    fun argbToFullRangeI420(argb: IntArray, width: Int, height: Int): ByteArray {
        require(width >= 2 && height >= 2 && width % 2 == 0 && height % 2 == 0) {
            "Dimensions must be even and >= 2, got ${width}x${height}"
        }
        val frameSize = width * height
        require(argb.size >= frameSize) {
            "ARGB buffer too small: ${argb.size} < $frameSize"
        }

        val yuv = ByteArray(frameSize * 3 / 2)
        val uOffset = frameSize
        val vOffset = frameSize + frameSize / 4
        val halfW = width / 2

        val rows = IntArray(width * 2)
        var pairIndex = 0
        while (pairIndex < height) {
            val srcOff = pairIndex * width
            System.arraycopy(argb, srcOff, rows, 0, width * 2)
            encodeRowPair(rows, width, pairIndex, yuv, uOffset, vOffset, halfW)
            pairIndex += 2
        }
        return yuv
    }

    /**
     * Converts raw packed `[R, G, B, A]` byte memory directly to full-range I420
     * with ZERO color-space conversion (preserves Display P3 code values byte-for-byte).
     */
    fun rgbaBytesToFullRangeI420(rgba: ByteArray, width: Int, height: Int): ByteArray {
        require(width >= 2 && height >= 2 && width % 2 == 0 && height % 2 == 0) {
            "Dimensions must be even and >= 2, got ${width}x${height}"
        }
        val frameSize = width * height
        require(rgba.size >= frameSize * 4) {
            "RGBA buffer too small: ${rgba.size} < ${frameSize * 4}"
        }

        val yuv = ByteArray(frameSize * 3 / 2)
        val uOffset = frameSize
        val vOffset = frameSize + frameSize / 4
        val halfW = width / 2
        val rowStride = width * 4

        var rowY = 0
        while (rowY < height) {
            val yRow0 = rowY * width
            val yRow1 = yRow0 + width
            val uvRow = (rowY / 2) * halfW
            val bRow0 = rowY * rowStride
            val bRow1 = bRow0 + rowStride

            var x = 0
            var uvIdx = 0
            while (x < width) {
                val i00 = bRow0 + x * 4
                val i01 = i00 + 4
                val i10 = bRow1 + x * 4
                val i11 = i10 + 4

                val r00 = rgba[i00].toInt() and 0xFF
                val g00 = rgba[i00 + 1].toInt() and 0xFF
                val b00 = rgba[i00 + 2].toInt() and 0xFF

                val r01 = rgba[i01].toInt() and 0xFF
                val g01 = rgba[i01 + 1].toInt() and 0xFF
                val b01 = rgba[i01 + 2].toInt() and 0xFF

                val r10 = rgba[i10].toInt() and 0xFF
                val g10 = rgba[i10 + 1].toInt() and 0xFF
                val b10 = rgba[i10 + 2].toInt() and 0xFF

                val r11 = rgba[i11].toInt() and 0xFF
                val g11 = rgba[i11 + 1].toInt() and 0xFF
                val b11 = rgba[i11 + 2].toInt() and 0xFF

                yuv[yRow0 + x] = ((77 * r00 + 150 * g00 + 29 * b00 + 128) shr 8).coerceIn(0, 255).toByte()
                yuv[yRow0 + x + 1] = ((77 * r01 + 150 * g01 + 29 * b01 + 128) shr 8).coerceIn(0, 255).toByte()
                yuv[yRow1 + x] = ((77 * r10 + 150 * g10 + 29 * b10 + 128) shr 8).coerceIn(0, 255).toByte()
                yuv[yRow1 + x + 1] = ((77 * r11 + 150 * g11 + 29 * b11 + 128) shr 8).coerceIn(0, 255).toByte()

                val rAvg = (r00 + r01 + r10 + r11 + 2) shr 2
                val gAvg = (g00 + g01 + g10 + g11 + 2) shr 2
                val bAvg = (b00 + b01 + b10 + b11 + 2) shr 2

                val u = (((-43 * rAvg - 85 * gAvg + 128 * bAvg + 128) shr 8) + 128).coerceIn(0, 255)
                val v = (((128 * rAvg - 107 * gAvg - 21 * bAvg + 128) shr 8) + 128).coerceIn(0, 255)

                yuv[uOffset + uvRow + uvIdx] = u.toByte()
                yuv[vOffset + uvRow + uvIdx] = v.toByte()

                x += 2
                uvIdx++
            }
            rowY += 2
        }
        return yuv
    }

    /**
     * Converts an `ARGB_8888` [Bitmap] preserving raw Display P3 / wide-gamut channel
     * values without letting Android's `getPixels()` silently convert them to sRGB.
     */
    fun bitmapToFullRangeI420(bitmap: Bitmap): ByteArray {
        val width = bitmap.width
        val height = bitmap.height
        require(width >= 2 && height >= 2 && width % 2 == 0 && height % 2 == 0) {
            "Bitmap dimensions must be even and >= 2, got ${width}x${height}"
        }

        val originalCs = bitmap.colorSpace
        val needsRetag = originalCs != null && !originalCs.isSrgb

        if (!needsRetag || bitmap.isMutable) {
            val retagged = if (needsRetag) {
                try {
                    bitmap.setColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
                    true
                } catch (_: Throwable) {
                    false
                }
            } else {
                true
            }
            if (retagged) {
                return try {
                    val frameSize = width * height
                    val yuv = ByteArray(frameSize * 3 / 2)
                    val uOffset = frameSize
                    val vOffset = frameSize + frameSize / 4
                    val halfW = width / 2
                    val rowPair = IntArray(width * 2)
                    var y = 0
                    while (y < height) {
                        bitmap.getPixels(rowPair, 0, width, 0, y, width, 2)
                        encodeRowPair(rowPair, width, y, yuv, uOffset, vOffset, halfW)
                        y += 2
                    }
                    yuv
                } finally {
                    if (originalCs != null && !originalCs.isSrgb) {
                        try {
                            bitmap.setColorSpace(originalCs)
                        } catch (_: Throwable) {
                        }
                    }
                }
            }
        }

        // Safe fallback for immutable wide-gamut bitmaps: copyPixelsToBuffer never converts ColorSpace
        val byteCount = width * height * 4
        val buf = ByteBuffer.allocate(byteCount)
        bitmap.copyPixelsToBuffer(buf)
        return rgbaBytesToFullRangeI420(buf.array(), width, height)
    }

    private fun encodeRowPair(
        twoRows: IntArray,
        width: Int,
        rowY: Int,
        yuv: ByteArray,
        uOffset: Int,
        vOffset: Int,
        halfW: Int
    ) {
        val yRow0 = rowY * width
        val yRow1 = yRow0 + width
        val uvRow = (rowY / 2) * halfW

        var x = 0
        var uvIdx = 0
        while (x < width) {
            val p00 = twoRows[x]
            val p01 = twoRows[x + 1]
            val p10 = twoRows[width + x]
            val p11 = twoRows[width + x + 1]

            val r00 = (p00 ushr 16) and 0xFF
            val g00 = (p00 ushr 8) and 0xFF
            val b00 = p00 and 0xFF

            val r01 = (p01 ushr 16) and 0xFF
            val g01 = (p01 ushr 8) and 0xFF
            val b01 = p01 and 0xFF

            val r10 = (p10 ushr 16) and 0xFF
            val g10 = (p10 ushr 8) and 0xFF
            val b10 = p10 and 0xFF

            val r11 = (p11 ushr 16) and 0xFF
            val g11 = (p11 ushr 8) and 0xFF
            val b11 = p11 and 0xFF

            // Full-range BT.601 Y (0..255): 0.299 R + 0.587 G + 0.114 B
            yuv[yRow0 + x] = ((77 * r00 + 150 * g00 + 29 * b00 + 128) shr 8).coerceIn(0, 255).toByte()
            yuv[yRow0 + x + 1] = ((77 * r01 + 150 * g01 + 29 * b01 + 128) shr 8).coerceIn(0, 255).toByte()
            yuv[yRow1 + x] = ((77 * r10 + 150 * g10 + 29 * b10 + 128) shr 8).coerceIn(0, 255).toByte()
            yuv[yRow1 + x + 1] = ((77 * r11 + 150 * g11 + 29 * b11 + 128) shr 8).coerceIn(0, 255).toByte()

            // Box-filtered 2x2 chroma average (full-range BT.601 U/V)
            val rAvg = (r00 + r01 + r10 + r11 + 2) shr 2
            val gAvg = (g00 + g01 + g10 + g11 + 2) shr 2
            val bAvg = (b00 + b01 + b10 + b11 + 2) shr 2

            val u = (((-43 * rAvg - 85 * gAvg + 128 * bAvg + 128) shr 8) + 128).coerceIn(0, 255)
            val v = (((128 * rAvg - 107 * gAvg - 21 * bAvg + 128) shr 8) + 128).coerceIn(0, 255)

            yuv[uOffset + uvRow + uvIdx] = u.toByte()
            yuv[vOffset + uvRow + uvIdx] = v.toByte()

            x += 2
            uvIdx++
        }
    }
}
