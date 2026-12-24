package io.github.macisi.hyperheic.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class JpegMetadataInspectorTest {

    @Test
    fun extractsExifMotionPhotoUltraHdrAndMultiChunkDisplayP3Icc() {
        val exifPayload = "Exif\u0000\u0000II*\u0000\u0008\u0000\u0000\u0000".toByteArray(Charsets.ISO_8859_1)
        val xmpBody = """
            <x:xmpmeta xmlns:GCamera="http://ns.google.com/photos/1.0/camera/" xmlns:hdrgm="http://ns.adobe.com/hdr-gain-map/1.0/">
                <rdf:Description GCamera:MotionPhoto="1" hdrgm:Version="1.0" />
            </x:xmpmeta>
        """.trimIndent()
        val xmpPayload = ("http://ns.adobe.com/xap/1.0/\u0000" + xmpBody).toByteArray(Charsets.UTF_8)

        val iccFull = ByteArray(160) { idx ->
            if (idx in 40..49) "Display P3"[idx - 40].code.toByte() else 0x20
        }
        val chunk1 = iccFull.copyOfRange(0, 80)
        val chunk2 = iccFull.copyOfRange(80, 160)
        val iccSeg1 = buildIccApp2Payload(seqNo = 1, total = 2, data = chunk1)
        val iccSeg2 = buildIccApp2Payload(seqNo = 2, total = 2, data = chunk2)

        val jpeg = ByteArrayOutputStream().apply {
            write(0xFF); write(0xD8) // SOI
            writeSegment(this, 0xE1, exifPayload)
            writeSegment(this, 0xE1, xmpPayload)
            writeSegment(this, 0xE2, iccSeg2) // out-of-order chunk test
            writeSegment(this, 0xE2, iccSeg1)
            write(0xFF); write(0xDA) // SOS
            write(0x00); write(0x02)
        }.toByteArray()

        val info = JpegMetadataInspector.inspectHeader(ByteArrayInputStream(jpeg))
        assertArrayEquals(exifPayload, info.rawExifBytes)
        assertTrue(info.isMotionPhoto)
        assertTrue(info.hasUltraHdrXmp)
        assertNotNull(info.iccProfileBytes)
        assertEquals(160, info.iccProfileBytes!!.size)
        assertArrayEquals(iccFull, info.iccProfileBytes)
        assertTrue(info.isDisplayP3)
    }

    @Test
    fun detectsMotionPhotoByFileNameAndDoesNotFalsePositivePlainSrgb() {
        assertTrue(JpegMetadataInspector.isMotionPhotoFileName("MVIMG_20261224_101500.jpg"))
        assertTrue(JpegMetadataInspector.isMotionPhotoFileName("LIVE_001.JPG"))
        assertFalse(JpegMetadataInspector.isMotionPhotoFileName("IMG_20261224_101500.jpg"))

        val srgbIcc = ByteArray(140) { idx ->
            if (idx in 20..23) "sRGB"[idx - 20].code.toByte() else 0x20
        }
        val jpeg = ByteArrayOutputStream().apply {
            write(0xFF); write(0xD8)
            writeSegment(this, 0xE2, buildIccApp2Payload(seqNo = 1, total = 1, data = srgbIcc))
            write(0xFF); write(0xD9) // EOI
        }.toByteArray()

        val info = JpegMetadataInspector.inspectHeader(ByteArrayInputStream(jpeg), displayName = "IMG_1234.jpg")
        assertFalse(info.isMotionPhoto)
        assertFalse(info.hasUltraHdrXmp)
        assertNotNull(info.iccProfileBytes)
        assertFalse(info.isDisplayP3)
    }

    private fun buildIccApp2Payload(seqNo: Int, total: Int, data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write("ICC_PROFILE\u0000".toByteArray(Charsets.ISO_8859_1))
        out.write(seqNo)
        out.write(total)
        out.write(data)
        return out.toByteArray()
    }

    private fun writeSegment(out: ByteArrayOutputStream, marker: Int, payload: ByteArray) {
        out.write(0xFF)
        out.write(marker)
        val len = payload.size + 2
        out.write((len ushr 8) and 0xFF)
        out.write(len and 0xFF)
        out.write(payload)
    }
}
