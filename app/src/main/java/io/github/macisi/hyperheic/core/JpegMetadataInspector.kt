package io.github.macisi.hyperheic.core

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.TreeMap

data class JpegHeaderInfo(
    val rawExifBytes: ByteArray? = null,
    val iccProfileBytes: ByteArray? = null,
    val isDisplayP3: Boolean = false,
    val isMotionPhoto: Boolean = false,
    val hasUltraHdrXmp: Boolean = false
)

/**
 * Pure-Kotlin single-pass JPEG header inspector extracting raw APP1 EXIF,
 * multi-chunk APP2 ICC_PROFILE (Display P3 detection), and APP1 XMP metadata
 * (Motion Photo / Live Photo & Ultra HDR Gainmap markers).
 */
object JpegMetadataInspector {
    private val EXIF_HEADER = byteArrayOf('E'.code.toByte(), 'x'.code.toByte(), 'i'.code.toByte(), 'f'.code.toByte(), 0, 0)
    private val XMP_HEADER = "http://ns.adobe.com/xap/1.0/\u0000".toByteArray(Charsets.ISO_8859_1)
    private val ICC_HEADER = "ICC_PROFILE\u0000".toByteArray(Charsets.ISO_8859_1)

    private val MOTION_PHOTO_MARKERS = listOf(
        "MotionPhoto=\"1\"",
        "MotionPhoto=\"true\"",
        "MotionPhoto>1<",
        "MotionPhoto>true<",
        "GCamera:MotionPhoto",
        "Camera:MotionPhoto",
        "MicroVideo=\"1\"",
        "GCamera:MicroVideo",
        "MiCamera:LivePhoto",
        "Item:Semantic=\"MotionPhoto\"",
        "MotionPhotoVersion"
    )

    private val ULTRA_HDR_MARKERS = listOf(
        "hdrgm:Version",
        "GainMap"
    )

    fun inspectHeader(
        inputStream: InputStream,
        maxBytesToScan: Int = 512 * 1024,
        displayName: String? = null
    ): JpegHeaderInfo {
        var rawExif: ByteArray? = null
        var isMotionPhoto = isMotionPhotoFileName(displayName)
        var hasUltraHdrXmp = false
        val iccChunks = TreeMap<Int, ByteArray>()
        var expectedIccTotal = 0

        val soi0 = inputStream.read()
        val soi1 = inputStream.read()
        if (soi0 != 0xFF || soi1 != 0xD8) {
            return JpegHeaderInfo(isMotionPhoto = isMotionPhoto)
        }

        var scannedBytes = 2
        while (scannedBytes < maxBytesToScan) {
            var b = inputStream.read()
            scannedBytes++
            if (b < 0 || b != 0xFF) break

            while (b == 0xFF) {
                b = inputStream.read()
                scannedBytes++
                if (b < 0) break
            }
            if (b < 0 || b == 0xDA || b == 0xD9) break
            if (b == 0x01 || b in 0xD0..0xD7) continue

            val lenHigh = inputStream.read()
            val lenLow = inputStream.read()
            scannedBytes += 2
            if (lenHigh < 0 || lenLow < 0) break
            val segmentLen = (lenHigh shl 8) or lenLow
            if (segmentLen < 2) break
            val payloadLen = segmentLen - 2

            if (scannedBytes + payloadLen > maxBytesToScan && b != 0xE1 && b != 0xE2) {
                break
            }

            when (b) {
                0xE1 -> {
                    if (payloadLen > maxBytesToScan) {
                        if (!skipExact(inputStream, payloadLen.toLong())) break
                        scannedBytes += payloadLen
                        continue
                    }
                    val payload = readExact(inputStream, payloadLen) ?: break
                    scannedBytes += payloadLen
                    when {
                        rawExif == null && payload.size >= EXIF_HEADER.size + 8 && startsWith(payload, EXIF_HEADER) -> {
                            rawExif = payload
                        }
                        payload.size > XMP_HEADER.size && startsWith(payload, XMP_HEADER) -> {
                            val xmpText = String(
                                payload,
                                XMP_HEADER.size,
                                payload.size - XMP_HEADER.size,
                                Charsets.UTF_8
                            )
                            if (!isMotionPhoto && containsMotionPhotoMarker(xmpText)) {
                                isMotionPhoto = true
                            }
                            if (!hasUltraHdrXmp && ULTRA_HDR_MARKERS.any { xmpText.contains(it, ignoreCase = true) }) {
                                hasUltraHdrXmp = true
                            }
                        }
                    }
                }
                0xE2 -> {
                    if (payloadLen >= ICC_HEADER.size + 2 && payloadLen <= maxBytesToScan) {
                        val payload = readExact(inputStream, payloadLen) ?: break
                        scannedBytes += payloadLen
                        if (startsWith(payload, ICC_HEADER)) {
                            val seqNo = payload[ICC_HEADER.size].toInt() and 0xFF
                            val totalCount = payload[ICC_HEADER.size + 1].toInt() and 0xFF
                            if (seqNo >= 1 && totalCount >= 1) {
                                expectedIccTotal = totalCount
                                iccChunks[seqNo] = payload.copyOfRange(ICC_HEADER.size + 2, payload.size)
                            }
                        }
                    } else {
                        if (!skipExact(inputStream, payloadLen.toLong())) break
                        scannedBytes += payloadLen
                    }
                }
                else -> {
                    if (!skipExact(inputStream, payloadLen.toLong())) break
                    scannedBytes += payloadLen
                }
            }
        }

        val iccBytes = assembleIccProfile(iccChunks, expectedIccTotal)
        val isDisplayP3 = iccBytes != null && detectDisplayP3(iccBytes)

        return JpegHeaderInfo(
            rawExifBytes = rawExif,
            iccProfileBytes = iccBytes,
            isDisplayP3 = isDisplayP3,
            isMotionPhoto = isMotionPhoto,
            hasUltraHdrXmp = hasUltraHdrXmp
        )
    }

    fun isMotionPhotoQuick(inputStream: InputStream, displayName: String? = null): Boolean {
        if (isMotionPhotoFileName(displayName)) return true
        return inspectHeader(
            inputStream = inputStream,
            maxBytesToScan = 128 * 1024,
            displayName = displayName
        ).isMotionPhoto
    }

    fun isMotionPhotoFileName(displayName: String?): Boolean {
        if (displayName.isNullOrBlank()) return false
        val upper = displayName.uppercase()
        return upper.startsWith("MVIMG_") || upper.startsWith("LIVE_")
    }

    fun detectDisplayP3(iccBytes: ByteArray): Boolean {
        if (iccBytes.size < 128) return false
        val ascii = String(iccBytes, Charsets.ISO_8859_1)
        if (ascii.contains("Display P3", ignoreCase = true) ||
            ascii.contains("DCI-P3", ignoreCase = true) ||
            ascii.contains("D65 P3", ignoreCase = true)
        ) {
            return true
        }
        // Check UTF-16BE ICC 'desc' / 'mluc' strings (e.g. "D\0i\0s\0p\0l\0a\0y\0 \0P\03")
        val utf16Ascii = StringBuilder(iccBytes.size / 2)
        var i = 1
        while (i < iccBytes.size) {
            val prev = iccBytes[i - 1].toInt() and 0xFF
            val cur = iccBytes[i].toInt() and 0xFF
            if (prev == 0 && cur in 0x20..0x7E) {
                utf16Ascii.append(cur.toChar())
            } else if (cur == 0 && prev in 0x20..0x7E) {
                utf16Ascii.append(prev.toChar())
            }
            i += 2
        }
        val decoded = utf16Ascii.toString()
        return decoded.contains("Display P3", ignoreCase = true) ||
            decoded.contains("DCI-P3", ignoreCase = true) ||
            decoded.contains("P3", ignoreCase = true)
    }

    private fun containsMotionPhotoMarker(xmp: String): Boolean {
        return MOTION_PHOTO_MARKERS.any { marker ->
            xmp.contains(marker, ignoreCase = true)
        }
    }

    private fun assembleIccProfile(chunks: TreeMap<Int, ByteArray>, expectedTotal: Int): ByteArray? {
        if (chunks.isEmpty() || expectedTotal <= 0) return null
        if (chunks.size < expectedTotal) return null
        val out = ByteArrayOutputStream()
        for (i in 1..expectedTotal) {
            val chunk = chunks[i] ?: return null
            out.write(chunk)
        }
        return out.toByteArray().takeIf { it.size >= 128 }
    }

    private fun startsWith(data: ByteArray, prefix: ByteArray): Boolean {
        if (data.size < prefix.size) return false
        for (i in prefix.indices) {
            if (data[i] != prefix[i]) return false
        }
        return true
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
