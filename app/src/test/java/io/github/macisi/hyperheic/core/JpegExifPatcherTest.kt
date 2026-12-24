package io.github.macisi.hyperheic.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream

class JpegExifPatcherTest {

    private val makerNoteSample = "Xiaomi-Leica-MakerNote-XYZ-12345".toByteArray(Charsets.US_ASCII)

    @Test
    fun patchesLittleEndianExifAndPreservesMakerNote() {
        val jpeg = buildMinimalJpegWithExif(littleEndian = true)
        val patched = JpegExifPatcher.extractAndPatchExif(jpeg, 4096, 3072)
        assertNotNull(patched)
        patched!!

        assertArrayEquals("Exif\u0000\u0000".toByteArray(Charsets.US_ASCII), patched.copyOfRange(0, 6))
        assertEquals('I'.code.toByte(), patched[6])
        assertEquals('I'.code.toByte(), patched[7])

        val ifd0 = 14
        assertEquals(1, readIfdShortValue(patched, ifd0, tag = 0x0112, littleEndian = true))
        assertEquals(4096L, readIfdDimValue(patched, ifd0, tag = 0x0100, littleEndian = true))
        assertEquals(3072L, readIfdDimValue(patched, ifd0, tag = 0x0101, littleEndian = true))

        val exifIfdRel = readIfdDimValue(patched, ifd0, tag = 0x8769, littleEndian = true)!!.toInt()
        val exifIfd = 6 + exifIfdRel
        assertEquals(4096L, readIfdDimValue(patched, exifIfd, tag = 0xA002, littleEndian = true))
        assertEquals(3072L, readIfdDimValue(patched, exifIfd, tag = 0xA003, littleEndian = true))

        val makerOffset = readIfdDimValue(patched, exifIfd, tag = 0x927C, littleEndian = true)!!.toInt()
        val actualMaker = patched.copyOfRange(6 + makerOffset, 6 + makerOffset + makerNoteSample.size)
        assertArrayEquals(makerNoteSample, actualMaker)
    }

    @Test
    fun patchesBigEndianExifAndPreservesMakerNote() {
        val jpeg = buildMinimalJpegWithExif(littleEndian = false)
        val patched = JpegExifPatcher.extractAndPatchExif(jpeg, 3072, 4096)
        assertNotNull(patched)
        patched!!

        assertEquals('M'.code.toByte(), patched[6])
        assertEquals('M'.code.toByte(), patched[7])

        val ifd0 = 14
        assertEquals(1, readIfdShortValue(patched, ifd0, tag = 0x0112, littleEndian = false))
        assertEquals(3072L, readIfdDimValue(patched, ifd0, tag = 0x0100, littleEndian = false))
        assertEquals(4096L, readIfdDimValue(patched, ifd0, tag = 0x0101, littleEndian = false))

        val exifIfdRel = readIfdDimValue(patched, ifd0, tag = 0x8769, littleEndian = false)!!.toInt()
        val exifIfd = 6 + exifIfdRel
        assertEquals(3072L, readIfdDimValue(patched, exifIfd, tag = 0xA002, littleEndian = false))
        assertEquals(4096L, readIfdDimValue(patched, exifIfd, tag = 0xA003, littleEndian = false))

        val makerOffset = readIfdDimValue(patched, exifIfd, tag = 0x927C, littleEndian = false)!!.toInt()
        val actualMaker = patched.copyOfRange(6 + makerOffset, 6 + makerOffset + makerNoteSample.size)
        assertArrayEquals(makerNoteSample, actualMaker)
    }

    @Test
    fun jpegWithoutExifReturnsNull() {
        val jpeg = byteArrayOf(
            0xFF.toByte(), 0xD8.toByte(),
            0xFF.toByte(), 0xE0.toByte(), 0x00, 0x07, 'J'.code.toByte(), 'F'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 0x00,
            0xFF.toByte(), 0xDA.toByte(), 0x00, 0x02,
            0xFF.toByte(), 0xD9.toByte()
        )
        assertNull(JpegExifPatcher.extractAndPatchExif(jpeg, 4096, 3072))
    }

    private fun buildMinimalJpegWithExif(littleEndian: Boolean): ByteArray {
        val tiff = ByteArrayOutputStream()
        if (littleEndian) {
            tiff.write('I'.code); tiff.write('I'.code)
        } else {
            tiff.write('M'.code); tiff.write('M'.code)
        }
        writeU16(tiff, 0x002A, littleEndian)
        writeU32(tiff, 8L, littleEndian)

        val ifd0Size = 2 + 4 * 12 + 4
        val exifIfdOffset = 8 + ifd0Size
        val exifIfdSize = 2 + 3 * 12 + 4
        val makerNoteOffset = exifIfdOffset + exifIfdSize

        writeU16(tiff, 4, littleEndian)
        writeIfdEntry(tiff, 0x0100, 4, 1, 8192L, littleEndian)
        writeIfdEntry(tiff, 0x0101, 4, 1, 6144L, littleEndian)
        writeIfdShortEntry(tiff, 0x0112, 6, littleEndian)
        writeIfdEntry(tiff, 0x8769, 4, 1, exifIfdOffset.toLong(), littleEndian)
        writeU32(tiff, 0L, littleEndian)

        writeU16(tiff, 3, littleEndian)
        writeIfdEntry(tiff, 0xA002, 4, 1, 8192L, littleEndian)
        writeIfdEntry(tiff, 0xA003, 4, 1, 6144L, littleEndian)
        writeIfdEntry(tiff, 0x927C, 7, makerNoteSample.size.toLong(), makerNoteOffset.toLong(), littleEndian)
        writeU32(tiff, 0L, littleEndian)

        tiff.write(makerNoteSample)

        val app1Payload = ByteArrayOutputStream().apply {
            write("Exif\u0000\u0000".toByteArray(Charsets.US_ASCII))
            write(tiff.toByteArray())
        }.toByteArray()

        val jpeg = ByteArrayOutputStream()
        jpeg.write(0xFF); jpeg.write(0xD8)
        jpeg.write(0xFF); jpeg.write(0xE1)
        val segLen = app1Payload.size + 2
        jpeg.write((segLen ushr 8) and 0xFF)
        jpeg.write(segLen and 0xFF)
        jpeg.write(app1Payload)
        jpeg.write(0xFF); jpeg.write(0xDA); jpeg.write(0x00); jpeg.write(0x02)
        jpeg.write(0xFF); jpeg.write(0xD9)
        return jpeg.toByteArray()
    }

    private fun writeIfdEntry(out: ByteArrayOutputStream, tag: Int, type: Int, count: Long, value: Long, le: Boolean) {
        writeU16(out, tag, le); writeU16(out, type, le); writeU32(out, count, le); writeU32(out, value, le)
    }

    private fun writeIfdShortEntry(out: ByteArrayOutputStream, tag: Int, value: Int, le: Boolean) {
        writeU16(out, tag, le); writeU16(out, 3, le); writeU32(out, 1L, le); writeU16(out, value, le)
        out.write(0); out.write(0)
    }

    private fun writeU16(out: ByteArrayOutputStream, value: Int, le: Boolean) {
        if (le) { out.write(value and 0xFF); out.write((value ushr 8) and 0xFF) }
        else { out.write((value ushr 8) and 0xFF); out.write(value and 0xFF) }
    }

    private fun writeU32(out: ByteArrayOutputStream, value: Long, le: Boolean) {
        if (le) {
            out.write((value and 0xFF).toInt())
            out.write(((value ushr 8) and 0xFF).toInt())
            out.write(((value ushr 16) and 0xFF).toInt())
            out.write(((value ushr 24) and 0xFF).toInt())
        } else {
            out.write(((value ushr 24) and 0xFF).toInt())
            out.write(((value ushr 16) and 0xFF).toInt())
            out.write(((value ushr 8) and 0xFF).toInt())
            out.write((value and 0xFF).toInt())
        }
    }

    private fun readU16(buf: ByteArray, pos: Int, le: Boolean): Int {
        val b0 = buf[pos].toInt() and 0xFF
        val b1 = buf[pos + 1].toInt() and 0xFF
        return if (le) b0 or (b1 shl 8) else (b0 shl 8) or b1
    }

    private fun readU32(buf: ByteArray, pos: Int, le: Boolean): Long {
        val b0 = buf[pos].toLong() and 0xFF
        val b1 = buf[pos + 1].toLong() and 0xFF
        val b2 = buf[pos + 2].toLong() and 0xFF
        val b3 = buf[pos + 3].toLong() and 0xFF
        return if (le) b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
        else (b0 shl 24) or (b1 shl 16) or (b2 shl 8) or b3
    }

    private fun readIfdShortValue(buf: ByteArray, ifdPos: Int, tag: Int, littleEndian: Boolean): Int? {
        val count = readU16(buf, ifdPos, littleEndian)
        for (i in 0 until count) {
            val e = ifdPos + 2 + i * 12
            if (readU16(buf, e, littleEndian) == tag) return readU16(buf, e + 8, littleEndian)
        }
        return null
    }

    private fun readIfdDimValue(buf: ByteArray, ifdPos: Int, tag: Int, littleEndian: Boolean): Long? {
        val count = readU16(buf, ifdPos, littleEndian)
        for (i in 0 until count) {
            val e = ifdPos + 2 + i * 12
            if (readU16(buf, e, littleEndian) == tag) return readU32(buf, e + 8, littleEndian)
        }
        return null
    }
}
