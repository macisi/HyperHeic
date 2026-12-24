package io.github.macisi.hyperheic.core

import java.io.ByteArrayInputStream
import java.io.InputStream

/**
 * Extracts raw APP1 EXIF segment ("Exif\0\0" + TIFF block) from a JPEG and patches
 * Orientation -> 1 and dimension tags in-place, preserving all other metadata
 * (including MakerNotes, Xiaomi/Leica tags, GPS, timestamps, lens info) byte-for-byte.
 */
object JpegExifPatcher {
    private val EXIF_HEADER = byteArrayOf('E'.code.toByte(), 'x'.code.toByte(), 'i'.code.toByte(), 'f'.code.toByte(), 0, 0)

    private const val TAG_IMAGE_WIDTH = 0x0100
    private const val TAG_IMAGE_LENGTH = 0x0101
    private const val TAG_ORIENTATION = 0x0112
    private const val TAG_EXIF_IFD_POINTER = 0x8769
    private const val TAG_PIXEL_X_DIMENSION = 0xA002
    private const val TAG_PIXEL_Y_DIMENSION = 0xA003

    private const val TYPE_SHORT = 3
    private const val TYPE_LONG = 4

    fun extractAndPatchExif(jpegBytes: ByteArray, newWidth: Int, newHeight: Int): ByteArray? {
        return extractAndPatchExif(ByteArrayInputStream(jpegBytes), newWidth, newHeight)
    }

    fun extractAndPatchExif(inputStream: InputStream, newWidth: Int, newHeight: Int): ByteArray? {
        val raw = extractRawExif(inputStream) ?: return null
        return patchExifDimensionsAndOrientation(raw, newWidth, newHeight)
    }

    /**
     * Reads JPEG markers up to SOS/EOI and returns the raw APP1 EXIF payload starting with "Exif\0\0".
     */
    fun extractRawExif(inputStream: InputStream): ByteArray? {
        val soi0 = inputStream.read()
        val soi1 = inputStream.read()
        if (soi0 != 0xFF || soi1 != 0xD8) return null

        while (true) {
            var b = inputStream.read()
            if (b < 0 || b != 0xFF) return null

            while (b == 0xFF) {
                b = inputStream.read()
                if (b < 0) return null
            }

            if (b == 0xDA || b == 0xD9) return null
            if (b == 0x01 || b in 0xD0..0xD7) continue

            val lenHigh = inputStream.read()
            val lenLow = inputStream.read()
            if (lenHigh < 0 || lenLow < 0) return null
            val segmentLen = (lenHigh shl 8) or lenLow
            if (segmentLen < 2) return null
            val payloadLen = segmentLen - 2

            if (b == 0xE1 && payloadLen >= EXIF_HEADER.size + 8) {
                val payload = readExact(inputStream, payloadLen) ?: return null
                if (startsWithExifHeader(payload)) {
                    return payload
                }
            } else {
                if (!skipExact(inputStream, payloadLen.toLong())) return null
            }
        }
    }

    /**
     * Patches Orientation (0x0112 -> 1), IFD0 dimensions (0x0100/0x0101), and ExifIFD
     * dimensions (0xA002/0xA003) in a copy of [exifBytes] (starting with "Exif\0\0").
     */
    fun patchExifDimensionsAndOrientation(
        exifBytes: ByteArray,
        newWidth: Int,
        newHeight: Int
    ): ByteArray? {
        if (!startsWithExifHeader(exifBytes)) return null
        val tiffStart = EXIF_HEADER.size
        if (exifBytes.size < tiffStart + 8) return null

        val out = exifBytes.copyOf()
        val byte0 = out[tiffStart].toInt() and 0xFF
        val byte1 = out[tiffStart + 1].toInt() and 0xFF
        val littleEndian = when {
            byte0 == 'I'.code && byte1 == 'I'.code -> true
            byte0 == 'M'.code && byte1 == 'M'.code -> false
            else -> return null
        }

        val magic = readU16(out, tiffStart + 2, littleEndian)
        if (magic != 0x002A) return null

        val ifd0RelOffset = readU32(out, tiffStart + 4, littleEndian)
        val ifd0Pos = tiffStart.toLong() + ifd0RelOffset
        if (ifd0Pos < tiffStart + 8L || ifd0Pos + 2L > out.size) return null

        val safeWidth = newWidth.coerceAtLeast(1)
        val safeHeight = newHeight.coerceAtLeast(1)
        var exifIfdRelOffset: Long? = null

        walkIfd(out, ifd0Pos.toInt(), littleEndian) { tag, type, count, entryPos ->
            when (tag) {
                TAG_ORIENTATION -> {
                    if (type == TYPE_SHORT && count == 1L) {
                        writeShortValue(out, entryPos + 8, 1, littleEndian)
                    }
                }
                TAG_IMAGE_WIDTH -> writeDimensionValue(out, entryPos + 8, type, count, safeWidth, littleEndian)
                TAG_IMAGE_LENGTH -> writeDimensionValue(out, entryPos + 8, type, count, safeHeight, littleEndian)
                TAG_EXIF_IFD_POINTER -> {
                    if (count == 1L && (type == TYPE_LONG || type == TYPE_SHORT)) {
                        exifIfdRelOffset = if (type == TYPE_LONG) {
                            readU32(out, entryPos + 8, littleEndian)
                        } else {
                            readU16(out, entryPos + 8, littleEndian).toLong()
                        }
                    }
                }
            }
        }

        val subOffset = exifIfdRelOffset
        if (subOffset != null) {
            val exifIfdPos = tiffStart.toLong() + subOffset
            if (exifIfdPos >= tiffStart + 8L && exifIfdPos + 2L <= out.size) {
                walkIfd(out, exifIfdPos.toInt(), littleEndian) { tag, type, count, entryPos ->
                    when (tag) {
                        TAG_PIXEL_X_DIMENSION -> writeDimensionValue(out, entryPos + 8, type, count, safeWidth, littleEndian)
                        TAG_PIXEL_Y_DIMENSION -> writeDimensionValue(out, entryPos + 8, type, count, safeHeight, littleEndian)
                    }
                }
            }
        }

        return out
    }

    private inline fun walkIfd(
        buf: ByteArray,
        ifdPos: Int,
        littleEndian: Boolean,
        onEntry: (tag: Int, type: Int, count: Long, entryPos: Int) -> Unit
    ) {
        if (ifdPos < 0 || ifdPos + 2 > buf.size) return
        val entryCount = readU16(buf, ifdPos, littleEndian)
        var entryPos = ifdPos + 2
        for (i in 0 until entryCount) {
            if (entryPos + 12 > buf.size) return
            val tag = readU16(buf, entryPos, littleEndian)
            val type = readU16(buf, entryPos + 2, littleEndian)
            val count = readU32(buf, entryPos + 4, littleEndian)
            onEntry(tag, type, count, entryPos)
            entryPos += 12
        }
    }

    private fun writeDimensionValue(
        buf: ByteArray,
        valuePos: Int,
        type: Int,
        count: Long,
        value: Int,
        littleEndian: Boolean
    ) {
        if (count != 1L) return
        when (type) {
            TYPE_SHORT -> if (value <= 0xFFFF) writeShortValue(buf, valuePos, value, littleEndian)
            TYPE_LONG -> writeU32(buf, valuePos, value.toLong(), littleEndian)
        }
    }

    private fun writeShortValue(buf: ByteArray, pos: Int, value: Int, littleEndian: Boolean) {
        if (pos + 4 > buf.size) return
        writeU16(buf, pos, value, littleEndian)
        buf[pos + 2] = 0
        buf[pos + 3] = 0
    }

    private fun startsWithExifHeader(bytes: ByteArray): Boolean {
        if (bytes.size < EXIF_HEADER.size) return false
        for (i in EXIF_HEADER.indices) {
            if (bytes[i] != EXIF_HEADER[i]) return false
        }
        return true
    }

    private fun readU16(buf: ByteArray, pos: Int, littleEndian: Boolean): Int {
        val b0 = buf[pos].toInt() and 0xFF
        val b1 = buf[pos + 1].toInt() and 0xFF
        return if (littleEndian) b0 or (b1 shl 8) else (b0 shl 8) or b1
    }

    private fun readU32(buf: ByteArray, pos: Int, littleEndian: Boolean): Long {
        val b0 = buf[pos].toLong() and 0xFF
        val b1 = buf[pos + 1].toLong() and 0xFF
        val b2 = buf[pos + 2].toLong() and 0xFF
        val b3 = buf[pos + 3].toLong() and 0xFF
        return if (littleEndian) {
            b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
        } else {
            (b0 shl 24) or (b1 shl 16) or (b2 shl 8) or b3
        }
    }

    private fun writeU16(buf: ByteArray, pos: Int, value: Int, littleEndian: Boolean) {
        val v = value and 0xFFFF
        if (littleEndian) {
            buf[pos] = (v and 0xFF).toByte()
            buf[pos + 1] = ((v ushr 8) and 0xFF).toByte()
        } else {
            buf[pos] = ((v ushr 8) and 0xFF).toByte()
            buf[pos + 1] = (v and 0xFF).toByte()
        }
    }

    private fun writeU32(buf: ByteArray, pos: Int, value: Long, littleEndian: Boolean) {
        if (littleEndian) {
            buf[pos] = (value and 0xFF).toByte()
            buf[pos + 1] = ((value ushr 8) and 0xFF).toByte()
            buf[pos + 2] = ((value ushr 16) and 0xFF).toByte()
            buf[pos + 3] = ((value ushr 24) and 0xFF).toByte()
        } else {
            buf[pos] = ((value ushr 24) and 0xFF).toByte()
            buf[pos + 1] = ((value ushr 16) and 0xFF).toByte()
            buf[pos + 2] = ((value ushr 8) and 0xFF).toByte()
            buf[pos + 3] = (value and 0xFF).toByte()
        }
    }

    private fun readExact(input: InputStream, count: Int): ByteArray? {
        val buf = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = input.read(buf, offset, count - offset)
            if (read <= 0) return null
            offset += read
        }
        return buf
    }

    private fun skipExact(input: InputStream, count: Long): Boolean {
        var remaining = count
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                val single = input.read()
                if (single < 0) return false
                remaining -= 1L
            }
        }
        return true
    }
}
