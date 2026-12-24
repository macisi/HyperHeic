package io.github.macisi.hyperheic.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class HeicGainmapMuxerTest {

    @Test
    fun mergesBaseAndGainmapWithValidTmapAndIlocOffsets() {
        val basePayload = "BASE_HEVC_PAYLOAD_123456".toByteArray(Charsets.US_ASCII)
        val gainPayload = "GAINMAP_HEVC_PAYLOAD_789".toByteArray(Charsets.US_ASCII)
        val tmapPayload = byteArrayOf(0x00, 0x00, 0x00, 0x00, 0x00, 0x40, 0x11, 0x22)

        val baseHeic = buildSyntheticHeic(itemId = 1, width = 4096, height = 3072, payload = basePayload)
        val gainHeic = buildSyntheticHeic(itemId = 1, width = 2048, height = 1536, payload = gainPayload)

        val merged = HeicGainmapMuxer.mergeBaseAndGainmap(
            baseHeic = baseHeic,
            gainmapHeic = gainHeic,
            tmapPayload = tmapPayload,
            primaryWidth = 4096,
            primaryHeight = 3072
        )
        assertNotNull(merged)
        merged!!

        val topBoxes = readBoxes(merged, 0, merged.size)
        val ftyp = topBoxes.first { it.type == "ftyp" }
        val meta = topBoxes.first { it.type == "meta" }
        assertTrue(topBoxes.any { it.type == "mdat" })

        val brands = mutableListOf<String>()
        var bp = ftyp.payloadStart + 8
        while (bp + 4 <= ftyp.end) {
            brands.add(String(merged, bp, 4, Charsets.ISO_8859_1))
            bp += 4
        }
        assertTrue(brands.contains("heic"))
        assertTrue(brands.contains("tmap"))

        val metaChildren = readBoxes(merged, meta.payloadStart + 4, meta.end)
        val pitm = metaChildren.first { it.type == "pitm" }
        assertEquals(1, readU16BE(merged, pitm.payloadStart + 4))

        val iinf = metaChildren.first { it.type == "iinf" }
        assertEquals(3, readU16BE(merged, iinf.payloadStart + 4))
        val infeBoxes = readBoxes(merged, iinf.payloadStart + 6, iinf.end)
        assertEquals(3, infeBoxes.size)
        assertEquals(1, readU24BE(merged, infeBoxes[1].payloadStart + 1) and 1)
        assertEquals("tmap", String(merged, infeBoxes[2].payloadStart + 8, 4, Charsets.ISO_8859_1))

        val iref = metaChildren.first { it.type == "iref" }
        val dimg = readBoxes(merged, iref.payloadStart + 4, iref.end).first { it.type == "dimg" }
        assertEquals(3, readU16BE(merged, dimg.payloadStart))
        assertEquals(2, readU16BE(merged, dimg.payloadStart + 2))
        assertEquals(1, readU16BE(merged, dimg.payloadStart + 4))
        assertEquals(2, readU16BE(merged, dimg.payloadStart + 6))

        val grpl = metaChildren.first { it.type == "grpl" }
        val altr = readBoxes(merged, grpl.payloadStart, grpl.end).first { it.type == "altr" }
        assertEquals(2L, readU32BE(merged, altr.payloadStart + 8))
        assertEquals(3L, readU32BE(merged, altr.payloadStart + 12))
        assertEquals(1L, readU32BE(merged, altr.payloadStart + 16))

        val iloc = metaChildren.first { it.type == "iloc" }
        var p = iloc.payloadStart + 6
        val itemCount = readU16BE(merged, p); p += 2
        assertEquals(3, itemCount)
        val resolved = mutableMapOf<Int, ByteArray>()
        repeat(itemCount) {
            val itemId = readU16BE(merged, p); p += 2
            p += 2; p += 2
            val offset = readU32BE(merged, p).toInt(); p += 4
            val length = readU32BE(merged, p).toInt(); p += 4
            resolved[itemId] = merged.copyOfRange(offset, offset + length)
        }
        assertArrayEquals(basePayload, resolved[1])
        assertArrayEquals(gainPayload, resolved[2])
        assertArrayEquals(tmapPayload, resolved[3])
    }

    @Test
    fun injectsIccColrProfIntoBaseHeicWithValidIloc() {
        val basePayload = "BASE_P3_HEVC_PAYLOAD".toByteArray(Charsets.US_ASCII)
        val fakeIcc = ByteArray(140) { i ->
            if (i in 10..19) "Display P3"[i - 10].code.toByte() else i.toByte()
        }
        val baseHeic = buildSyntheticHeic(itemId = 1, width = 4096, height = 3072, payload = basePayload)

        val injected = HeicGainmapMuxer.injectIccProfile(baseHeic, fakeIcc)
        assertNotNull(injected)
        injected!!

        val meta = readBoxes(injected, 0, injected.size).first { it.type == "meta" }
        val metaChildren = readBoxes(injected, meta.payloadStart + 4, meta.end)
        val iprp = metaChildren.first { it.type == "iprp" }
        val ipco = readBoxes(injected, iprp.payloadStart, iprp.end).first { it.type == "ipco" }
        val ipcoBoxes = readBoxes(injected, ipco.payloadStart, ipco.end)
        val colr = ipcoBoxes.firstOrNull { it.type == "colr" }
        assertNotNull(colr)
        assertEquals("prof", String(injected, colr!!.payloadStart, 4, Charsets.ISO_8859_1))
        assertArrayEquals(fakeIcc, injected.copyOfRange(colr.payloadStart + 4, colr.end))

        // Verify iloc points directly at basePayload
        val iloc = metaChildren.first { it.type == "iloc" }
        var p = iloc.payloadStart + 6
        assertEquals(1, readU16BE(injected, p)); p += 2
        assertEquals(1, readU16BE(injected, p)); p += 2
        p += 4
        val offset = readU32BE(injected, p).toInt(); p += 4
        val length = readU32BE(injected, p).toInt()
        assertArrayEquals(basePayload, injected.copyOfRange(offset, offset + length))
    }

    @Test
    fun mergesBaseAndGainmapWithIccProfileBoundToPrimary() {
        val basePayload = "BASE_HDR_P3".toByteArray(Charsets.US_ASCII)
        val gainPayload = "GAIN_HDR_P3".toByteArray(Charsets.US_ASCII)
        val tmapPayload = byteArrayOf(0x00, 0x00, 0x00, 0x00)
        val fakeIcc = ByteArray(128) { it.toByte() }

        val merged = HeicGainmapMuxer.mergeBaseAndGainmap(
            baseHeic = buildSyntheticHeic(1, 4096, 3072, basePayload),
            gainmapHeic = buildSyntheticHeic(1, 2048, 1536, gainPayload),
            tmapPayload = tmapPayload,
            primaryWidth = 4096,
            primaryHeight = 3072,
            iccProfile = fakeIcc
        )
        assertNotNull(merged)
        merged!!

        val meta = readBoxes(merged, 0, merged.size).first { it.type == "meta" }
        val iprp = readBoxes(merged, meta.payloadStart + 4, meta.end).first { it.type == "iprp" }
        val iprpChildren = readBoxes(merged, iprp.payloadStart, iprp.end)
        val ipco = iprpChildren.first { it.type == "ipco" }
        val ipcoBoxes = readBoxes(merged, ipco.payloadStart, ipco.end)
        val colrIndex = ipcoBoxes.indexOfFirst { it.type == "colr" } + 1
        assertTrue(colrIndex > 0)

        // Verify essential colr(prof) is bound to BOTH primary item (1) AND tmap item (3)
        val ipma = iprpChildren.first { it.type == "ipma" }
        var p = ipma.payloadStart + 4
        val entryCount = readU32BE(merged, p).toInt(); p += 4
        val assocsByItem = mutableMapOf<Int, List<Pair<Boolean, Int>>>()
        repeat(entryCount) {
            val itemId = readU16BE(merged, p); p += 2
            val cnt = merged[p++].toInt() and 0xFF
            val list = mutableListOf<Pair<Boolean, Int>>()
            repeat(cnt) {
                val raw = merged[p++].toInt() and 0xFF
                list.add(((raw and 0x80) != 0) to (raw and 0x7F))
            }
            assocsByItem[itemId] = list
        }
        assertTrue("Primary item must bind essential colr", assocsByItem[1]?.contains(true to colrIndex) == true)
        assertTrue("tmap item must bind essential colr", assocsByItem[3]?.contains(true to colrIndex) == true)
    }

    private fun buildSyntheticHeic(itemId: Int, width: Int, height: Int, payload: ByteArray): ByteArray {
        val ftyp = box("ftyp", ByteArrayOutputStream().apply {
            writeFourCC(this, "heic"); writeU32BE(this, 0L)
            writeFourCC(this, "mif1"); writeFourCC(this, "heic")
        }.toByteArray())
        val hdlr = box("hdlr", ByteArrayOutputStream().apply {
            write(0); writeU24BE(this, 0); writeU32BE(this, 0L); writeFourCC(this, "pict")
            writeU32BE(this, 0L); writeU32BE(this, 0L); writeU32BE(this, 0L); write(0)
        }.toByteArray())
        val pitm = box("pitm", ByteArrayOutputStream().apply {
            write(0); writeU24BE(this, 0); writeU16BE(this, itemId)
        }.toByteArray())
        val infe = box("infe", ByteArrayOutputStream().apply {
            write(2); writeU24BE(this, 0); writeU16BE(this, itemId)
            writeU16BE(this, 0); writeFourCC(this, "hvc1"); write(0)
        }.toByteArray())
        val iinf = box("iinf", ByteArrayOutputStream().apply {
            write(0); writeU24BE(this, 0); writeU16BE(this, 1); write(infe)
        }.toByteArray())
        val ispe = box("ispe", ByteArrayOutputStream().apply {
            write(0); writeU24BE(this, 0); writeU32BE(this, width.toLong()); writeU32BE(this, height.toLong())
        }.toByteArray())
        val ipma = box("ipma", ByteArrayOutputStream().apply {
            write(0); writeU24BE(this, 0); writeU32BE(this, 1L)
            writeU16BE(this, itemId); write(1); write(0x81)
        }.toByteArray())
        val iprp = box("iprp", box("ipco", ispe) + ipma)

        fun makeIloc(offset: Long): ByteArray = box("iloc", ByteArrayOutputStream().apply {
            write(0); writeU24BE(this, 0); write(0x44); write(0x00)
            writeU16BE(this, 1); writeU16BE(this, itemId); writeU16BE(this, 0)
            writeU16BE(this, 1); writeU32BE(this, offset); writeU32BE(this, payload.size.toLong())
        }.toByteArray())

        val placeholderMeta = box("meta", byteArrayOf(0, 0, 0, 0) + hdlr + pitm + iinf + makeIloc(0L) + iprp)
        val mdatDataOffset = (ftyp.size + placeholderMeta.size + 8).toLong()
        val finalMeta = box("meta", byteArrayOf(0, 0, 0, 0) + hdlr + pitm + iinf + makeIloc(mdatDataOffset) + iprp)
        return ftyp + finalMeta + box("mdat", payload)
    }

    private data class BoxRef(val type: String, val start: Int, val payloadStart: Int, val end: Int)

    private fun readBoxes(data: ByteArray, start: Int, end: Int): List<BoxRef> {
        val list = mutableListOf<BoxRef>()
        var pos = start
        while (pos + 8 <= end) {
            val size = readU32BE(data, pos).toInt()
            val type = String(data, pos + 4, 4, Charsets.ISO_8859_1)
            list.add(BoxRef(type, pos, pos + 8, pos + size))
            pos += size
        }
        return list
    }

    private fun box(type: String, payload: ByteArray): ByteArray = ByteArrayOutputStream().apply {
        writeU32BE(this, (8 + payload.size).toLong()); writeFourCC(this, type); write(payload)
    }.toByteArray()

    private fun writeFourCC(out: ByteArrayOutputStream, s: String) =
        out.write(s.toByteArray(Charsets.ISO_8859_1), 0, 4)

    private fun writeU16BE(out: ByteArrayOutputStream, v: Int) {
        out.write((v ushr 8) and 0xFF); out.write(v and 0xFF)
    }

    private fun writeU24BE(out: ByteArrayOutputStream, v: Int) {
        out.write((v ushr 16) and 0xFF); out.write((v ushr 8) and 0xFF); out.write(v and 0xFF)
    }

    private fun writeU32BE(out: ByteArrayOutputStream, v: Long) {
        out.write(((v ushr 24) and 0xFF).toInt())
        out.write(((v ushr 16) and 0xFF).toInt())
        out.write(((v ushr 8) and 0xFF).toInt())
        out.write((v and 0xFF).toInt())
    }

    private fun readU16BE(data: ByteArray, pos: Int): Int =
        ((data[pos].toInt() and 0xFF) shl 8) or (data[pos + 1].toInt() and 0xFF)

    private fun readU24BE(data: ByteArray, pos: Int): Int =
        ((data[pos].toInt() and 0xFF) shl 16) or ((data[pos + 1].toInt() and 0xFF) shl 8) or (data[pos + 2].toInt() and 0xFF)

    private fun readU32BE(data: ByteArray, pos: Int): Long =
        ((data[pos].toLong() and 0xFF) shl 24) or
            ((data[pos + 1].toLong() and 0xFF) shl 16) or
            ((data[pos + 2].toLong() and 0xFF) shl 8) or
            (data[pos + 3].toLong() and 0xFF)
}
