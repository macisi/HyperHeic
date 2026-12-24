package io.github.macisi.hyperheic.core

import java.io.ByteArrayOutputStream
import kotlin.math.max

/**
 * Merges a base SDR HEIC container and a gain-map HEIC container into a single
 * ISOBMFF HEIC container containing a `tmap` derived image item (ISO 21496-1),
 * `dimg` reference, `altr` entity group, and rewritten `iloc` offsets.
 */
object HeicGainmapMuxer {

    fun mergeBaseAndGainmap(
        baseHeic: ByteArray,
        gainmapHeic: ByteArray,
        tmapPayload: ByteArray,
        primaryWidth: Int,
        primaryHeight: Int,
        iccProfile: ByteArray? = null
    ): ByteArray? {
        return try {
            val base = parseHeic(baseHeic) ?: return null
            val gain = parseHeic(gainmapHeic) ?: return null

            val maxBaseItemId = base.items.maxOfOrNull { it.itemId } ?: return null
            val idShift = maxBaseItemId
            val shiftedGainPrimaryId = gain.primaryItemId + idShift
            val tmapItemId = max(
                maxBaseItemId,
                gain.items.maxOfOrNull { it.itemId + idShift } ?: maxBaseItemId
            ) + 1

            val compatBrands = base.compatibleBrands.toMutableList()
            if (!compatBrands.contains("tmap")) {
                compatBrands.add("tmap")
            }
            val ftypBox = buildFtypBox(base.majorBrand, base.minorVersion, compatBrands)

            val mergedItems = mutableListOf<InfeEntry>()
            mergedItems.addAll(base.items)
            for (item in gain.items) {
                val isGainPrimary = item.itemId == gain.primaryItemId
                val newFlags = if (isGainPrimary) item.flags or 0x000001 else item.flags
                mergedItems.add(item.copy(itemId = item.itemId + idShift, flags = newFlags))
            }
            mergedItems.add(
                InfeEntry(
                    itemId = tmapItemId,
                    protectionIndex = 0,
                    itemType = "tmap",
                    itemName = "GainMap",
                    flags = 0
                )
            )

            val mdatStream = ByteArrayOutputStream(baseHeic.size + gainmapHeic.size + tmapPayload.size)
            val ilocEntries = mutableListOf<IlocEntry>()

            for (entry in base.ilocEntries) {
                val relOffset = mdatStream.size().toLong()
                val bytes = extractItemBytes(baseHeic, base.idatPayload, entry) ?: return null
                mdatStream.write(bytes)
                ilocEntries.add(IlocEntry(entry.itemId, relOffset, bytes.size.toLong()))
            }

            for (entry in gain.ilocEntries) {
                val relOffset = mdatStream.size().toLong()
                val bytes = extractItemBytes(gainmapHeic, gain.idatPayload, entry) ?: return null
                mdatStream.write(bytes)
                ilocEntries.add(IlocEntry(entry.itemId + idShift, relOffset, bytes.size.toLong()))
            }

            val tmapRelOffset = mdatStream.size().toLong()
            mdatStream.write(tmapPayload)
            ilocEntries.add(IlocEntry(tmapItemId, tmapRelOffset, tmapPayload.size.toLong()))

            val mdatPayload = mdatStream.toByteArray()

            val mergedRefs = mutableListOf<IrefEntry>()
            mergedRefs.addAll(base.irefEntries)
            for (ref in gain.irefEntries) {
                mergedRefs.add(
                    IrefEntry(
                        refType = ref.refType,
                        fromItemId = ref.fromItemId + idShift,
                        toItemIds = ref.toItemIds.map { it + idShift }
                    )
                )
            }
            mergedRefs.add(
                IrefEntry(
                    refType = "dimg",
                    fromItemId = tmapItemId,
                    toItemIds = listOf(base.primaryItemId, shiftedGainPrimaryId)
                )
            )

            val baseIpcoCount = base.ipcoBoxes.size
            val mergedIpco = mutableListOf<ByteArray>()
            mergedIpco.addAll(base.ipcoBoxes)
            mergedIpco.addAll(gain.ipcoBoxes)
            val ispeIndex = mergedIpco.size + 1
            mergedIpco.add(buildIspeProperty(primaryWidth, primaryHeight))
            val pixiIndex = mergedIpco.size + 1
            mergedIpco.add(buildPixiProperty())
            val colrIndex = if (iccProfile != null && iccProfile.isNotEmpty()) {
                mergedIpco.add(buildColrProfProperty(iccProfile))
                mergedIpco.size
            } else {
                null
            }

            val baseColorTargetIds = base.items
                .filter { it.itemId == base.primaryItemId || it.itemType == "hvc1" || it.itemType == "av01" || it.itemType == "grid" }
                .map { it.itemId }
                .toSet()

            val mergedIpma = mutableListOf<IpmaEntry>()
            val seenBaseColorIds = mutableSetOf<Int>()
            for (entry in base.ipmaEntries) {
                if (colrIndex != null && entry.itemId in baseColorTargetIds) {
                    val filtered = entry.associations.filterNot { assoc ->
                        isColrProperty(base.ipcoBoxes, assoc.propertyIndex)
                    }
                    mergedIpma.add(
                        entry.copy(associations = filtered + PropertyAssoc(essential = true, propertyIndex = colrIndex))
                    )
                    seenBaseColorIds.add(entry.itemId)
                } else {
                    mergedIpma.add(entry)
                }
            }
            if (colrIndex != null) {
                for (targetId in baseColorTargetIds) {
                    if (targetId !in seenBaseColorIds) {
                        mergedIpma.add(
                            IpmaEntry(
                                itemId = targetId,
                                associations = listOf(PropertyAssoc(essential = true, propertyIndex = colrIndex))
                            )
                        )
                    }
                }
            }
            for (assoc in gain.ipmaEntries) {
                mergedIpma.add(
                    IpmaEntry(
                        itemId = assoc.itemId + idShift,
                        associations = assoc.associations.map { prop ->
                            PropertyAssoc(prop.essential, prop.propertyIndex + baseIpcoCount)
                        }
                    )
                )
            }
            val tmapAssociations = buildList {
                add(PropertyAssoc(essential = true, propertyIndex = ispeIndex))
                add(PropertyAssoc(essential = false, propertyIndex = pixiIndex))
                if (colrIndex != null) {
                    add(PropertyAssoc(essential = true, propertyIndex = colrIndex))
                }
            }
            mergedIpma.add(
                IpmaEntry(
                    itemId = tmapItemId,
                    associations = tmapAssociations
                )
            )

            val mergedGroups = base.groupBoxes.toMutableList()
            val nextGroupId = (base.maxGroupId + 1).coerceAtLeast(1)
            mergedGroups.add(buildAltrGroupBox(nextGroupId, listOf(tmapItemId, base.primaryItemId)))

            val hdlrBox = base.hdlrBox
            val pitmBox = buildPitmBox(base.primaryItemId)
            val iinfBox = buildIinfBox(mergedItems)
            val irefBox = buildIrefBox(mergedRefs)
            val iprpBox = buildIprpBox(mergedIpco, mergedIpma)
            val grplBox = buildGrplBox(mergedGroups)

            val placeholderIloc = buildIlocBox(ilocEntries, mdatDataStartOffset = 0L)
            val placeholderMeta = buildMetaBox(hdlrBox, pitmBox, iinfBox, placeholderIloc, irefBox, iprpBox, grplBox)

            val finalMdatDataStart = (ftypBox.size + placeholderMeta.size + 8).toLong()
            val finalIloc = buildIlocBox(ilocEntries, mdatDataStartOffset = finalMdatDataStart)
            if (finalIloc.size != placeholderIloc.size) return null

            val finalMeta = buildMetaBox(hdlrBox, pitmBox, iinfBox, finalIloc, irefBox, iprpBox, grplBox)
            val mdatBox = buildBox("mdat", mdatPayload)

            val result = ByteArrayOutputStream(ftypBox.size + finalMeta.size + mdatBox.size)
            result.write(ftypBox)
            result.write(finalMeta)
            result.write(mdatBox)
            result.toByteArray()
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Injects an ICC color profile (`colr` box with `prof` colour_type) into a base HEIC container
     * and binds it to the primary image item so wide-gamut Display P3 captures retain accurate colors.
     */
    fun injectIccProfile(baseHeic: ByteArray, iccProfile: ByteArray): ByteArray? {
        if (iccProfile.isEmpty()) return null
        return try {
            val base = parseHeic(baseHeic) ?: return null
            val ftypBox = buildFtypBox(base.majorBrand, base.minorVersion, base.compatibleBrands)

            val mdatStream = ByteArrayOutputStream(baseHeic.size)
            val ilocEntries = mutableListOf<IlocEntry>()
            for (entry in base.ilocEntries) {
                val relOffset = mdatStream.size().toLong()
                val bytes = extractItemBytes(baseHeic, base.idatPayload, entry) ?: return null
                mdatStream.write(bytes)
                ilocEntries.add(IlocEntry(entry.itemId, relOffset, bytes.size.toLong()))
            }
            val mdatPayload = mdatStream.toByteArray()

            val updatedIpco = base.ipcoBoxes.toMutableList()
            updatedIpco.add(buildColrProfProperty(iccProfile))
            val colrIndex = updatedIpco.size

            val targetIds = base.items
                .filter { it.itemId == base.primaryItemId || it.itemType == "hvc1" || it.itemType == "av01" || it.itemType == "grid" }
                .map { it.itemId }
                .toSet()

            val seenIds = mutableSetOf<Int>()
            val updatedIpma = base.ipmaEntries.map { entry ->
                if (entry.itemId in targetIds) {
                    val filtered = entry.associations.filterNot { assoc ->
                        isColrProperty(base.ipcoBoxes, assoc.propertyIndex)
                    }
                    seenIds.add(entry.itemId)
                    entry.copy(associations = filtered + PropertyAssoc(essential = true, propertyIndex = colrIndex))
                } else {
                    entry
                }
            }.toMutableList()
            for (targetId in targetIds) {
                if (targetId !in seenIds) {
                    updatedIpma.add(
                        IpmaEntry(
                            itemId = targetId,
                            associations = listOf(PropertyAssoc(essential = true, propertyIndex = colrIndex))
                        )
                    )
                }
            }

            val pitmBox = buildPitmBox(base.primaryItemId)
            val iinfBox = buildIinfBox(base.items)
            val irefBox = if (base.irefEntries.isNotEmpty()) buildIrefBox(base.irefEntries) else null
            val iprpBox = buildIprpBox(updatedIpco, updatedIpma)
            val grplBox = if (base.groupBoxes.isNotEmpty()) buildGrplBox(base.groupBoxes) else null

            val placeholderIloc = buildIlocBox(ilocEntries, mdatDataStartOffset = 0L)
            val placeholderMeta = buildMetaBox(base.hdlrBox, pitmBox, iinfBox, placeholderIloc, irefBox, iprpBox, grplBox)

            val finalMdatDataStart = (ftypBox.size + placeholderMeta.size + 8).toLong()
            val finalIloc = buildIlocBox(ilocEntries, mdatDataStartOffset = finalMdatDataStart)
            if (finalIloc.size != placeholderIloc.size) return null

            val finalMeta = buildMetaBox(base.hdlrBox, pitmBox, iinfBox, finalIloc, irefBox, iprpBox, grplBox)
            val mdatBox = buildBox("mdat", mdatPayload)

            val result = ByteArrayOutputStream(ftypBox.size + finalMeta.size + mdatBox.size)
            result.write(ftypBox)
            result.write(finalMeta)
            result.write(mdatBox)
            result.toByteArray()
        } catch (_: Throwable) {
            null
        }
    }

    private fun isColrProperty(ipcoBoxes: List<ByteArray>, oneBasedIndex: Int): Boolean {
        val idx = oneBasedIndex - 1
        if (idx !in ipcoBoxes.indices) return false
        val box = ipcoBoxes[idx]
        if (box.size < 8) return false
        return readFourCC(box, 4) == "colr"
    }

    private fun buildColrProfProperty(iccProfile: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(4 + iccProfile.size)
        writeFourCC(out, "prof")
        out.write(iccProfile)
        return buildBox("colr", out.toByteArray())
    }

    private data class Box(val type: String, val start: Int, val headerSize: Int, val size: Int) {
        val payloadStart: Int get() = start + headerSize
        val end: Int get() = start + size
    }

    private data class InfeEntry(
        val itemId: Int,
        val protectionIndex: Int,
        val itemType: String,
        val itemName: String,
        val flags: Int
    )

    private data class RawExtent(val offset: Long, val length: Long)

    private data class RawIlocEntry(
        val itemId: Int,
        val constructionMethod: Int,
        val baseOffset: Long,
        val extents: List<RawExtent>
    )

    private data class IlocEntry(val itemId: Int, val relativeOffset: Long, val length: Long)

    private data class IrefEntry(val refType: String, val fromItemId: Int, val toItemIds: List<Int>)

    private data class PropertyAssoc(val essential: Boolean, val propertyIndex: Int)

    private data class IpmaEntry(val itemId: Int, val associations: List<PropertyAssoc>)

    private data class ParsedHeic(
        val majorBrand: String,
        val minorVersion: Long,
        val compatibleBrands: List<String>,
        val hdlrBox: ByteArray,
        val primaryItemId: Int,
        val items: List<InfeEntry>,
        val ilocEntries: List<RawIlocEntry>,
        val irefEntries: List<IrefEntry>,
        val ipcoBoxes: List<ByteArray>,
        val ipmaEntries: List<IpmaEntry>,
        val groupBoxes: List<ByteArray>,
        val maxGroupId: Int,
        val idatPayload: ByteArray?
    )

    private fun parseHeic(data: ByteArray): ParsedHeic? {
        val topBoxes = readBoxes(data, 0, data.size)
        val ftyp = topBoxes.firstOrNull { it.type == "ftyp" } ?: return null
        val meta = topBoxes.firstOrNull { it.type == "meta" } ?: return null

        if (ftyp.size - ftyp.headerSize < 8) return null
        val majorBrand = readFourCC(data, ftyp.payloadStart)
        val minorVersion = readU32BE(data, ftyp.payloadStart + 4)
        val compatBrands = mutableListOf<String>()
        var bp = ftyp.payloadStart + 8
        while (bp + 4 <= ftyp.end) {
            compatBrands.add(readFourCC(data, bp))
            bp += 4
        }

        if (meta.end - meta.payloadStart < 4) return null
        val metaChildren = readBoxes(data, meta.payloadStart + 4, meta.end)

        val hdlr = metaChildren.firstOrNull { it.type == "hdlr" } ?: return null
        val pitm = metaChildren.firstOrNull { it.type == "pitm" } ?: return null
        val iinf = metaChildren.firstOrNull { it.type == "iinf" } ?: return null
        val iloc = metaChildren.firstOrNull { it.type == "iloc" } ?: return null
        val iprp = metaChildren.firstOrNull { it.type == "iprp" } ?: return null
        val iref = metaChildren.firstOrNull { it.type == "iref" }
        val grpl = metaChildren.firstOrNull { it.type == "grpl" }
        val idat = metaChildren.firstOrNull { it.type == "idat" }

        val hdlrBox = data.copyOfRange(hdlr.start, hdlr.end)
        val primaryItemId = parsePitm(data, pitm) ?: return null
        val items = parseIinf(data, iinf) ?: return null
        val ilocEntries = parseIloc(data, iloc) ?: return null
        val irefEntries = if (iref != null) parseIref(data, iref) ?: return null else emptyList()

        val iprpChildren = readBoxes(data, iprp.payloadStart, iprp.end)
        val ipco = iprpChildren.firstOrNull { it.type == "ipco" } ?: return null
        val ipma = iprpChildren.firstOrNull { it.type == "ipma" } ?: return null
        val ipcoBoxes = readBoxes(data, ipco.payloadStart, ipco.end).map { data.copyOfRange(it.start, it.end) }
        val ipmaEntries = parseIpma(data, ipma) ?: return null

        val groupBoxes = mutableListOf<ByteArray>()
        var maxGroupId = 0
        if (grpl != null) {
            for (gb in readBoxes(data, grpl.payloadStart, grpl.end)) {
                groupBoxes.add(data.copyOfRange(gb.start, gb.end))
                if (gb.end - gb.payloadStart >= 8) {
                    val gid = readU32BE(data, gb.payloadStart + 4).toInt()
                    if (gid > maxGroupId) maxGroupId = gid
                }
            }
        }

        val idatPayload = idat?.let { data.copyOfRange(it.payloadStart, it.end) }

        return ParsedHeic(
            majorBrand = majorBrand,
            minorVersion = minorVersion,
            compatibleBrands = compatBrands,
            hdlrBox = hdlrBox,
            primaryItemId = primaryItemId,
            items = items,
            ilocEntries = ilocEntries,
            irefEntries = irefEntries,
            ipcoBoxes = ipcoBoxes,
            ipmaEntries = ipmaEntries,
            groupBoxes = groupBoxes,
            maxGroupId = maxGroupId,
            idatPayload = idatPayload
        )
    }

    private fun extractItemBytes(data: ByteArray, idatPayload: ByteArray?, entry: RawIlocEntry): ByteArray? {
        val out = ByteArrayOutputStream()
        for (ext in entry.extents) {
            val len = ext.length.toInt()
            if (len < 0) return null
            val absStartLong = entry.baseOffset + ext.offset
            when (entry.constructionMethod) {
                0 -> {
                    val s = absStartLong.toInt()
                    if (s < 0 || s.toLong() + len.toLong() > data.size.toLong()) return null
                    out.write(data, s, len)
                }
                1 -> {
                    val idat = idatPayload ?: return null
                    val s = absStartLong.toInt()
                    if (s < 0 || s.toLong() + len.toLong() > idat.size.toLong()) return null
                    out.write(idat, s, len)
                }
                else -> return null
            }
        }
        return out.toByteArray()
    }

    private fun readBoxes(data: ByteArray, start: Int, end: Int): List<Box> {
        val boxes = mutableListOf<Box>()
        var pos = start
        while (pos + 8 <= end) {
            val size32 = readU32BE(data, pos)
            val type = readFourCC(data, pos + 4)
            var headerSize = 8
            val boxSize: Long = when (size32) {
                1L -> {
                    if (pos + 16 > end) break
                    headerSize = 16
                    readU64BE(data, pos + 8)
                }
                0L -> (end - pos).toLong()
                else -> size32
            }
            if (boxSize < headerSize || pos + boxSize > end.toLong()) break
            boxes.add(Box(type, pos, headerSize, boxSize.toInt()))
            pos += boxSize.toInt()
        }
        return boxes
    }

    private fun parsePitm(data: ByteArray, box: Box): Int? {
        val p = box.payloadStart
        if (box.end - p < 6) return null
        val version = data[p].toInt() and 0xFF
        return if (version == 0) {
            readU16BE(data, p + 4)
        } else {
            if (box.end - p < 8) return null
            readU32BE(data, p + 4).toInt()
        }
    }

    private fun parseIinf(data: ByteArray, box: Box): List<InfeEntry>? {
        val p = box.payloadStart
        if (box.end - p < 6) return null
        val version = data[p].toInt() and 0xFF
        val countOffset = p + 4
        val entryCount: Int
        val childrenStart: Int
        if (version == 0) {
            entryCount = readU16BE(data, countOffset)
            childrenStart = countOffset + 2
        } else {
            if (box.end - p < 8) return null
            entryCount = readU32BE(data, countOffset).toInt()
            childrenStart = countOffset + 4
        }

        val entries = mutableListOf<InfeEntry>()
        val childBoxes = readBoxes(data, childrenStart, box.end)
        for (i in 0 until minOf(entryCount, childBoxes.size)) {
            val infe = childBoxes[i]
            if (infe.type != "infe" || infe.end - infe.payloadStart < 4) continue
            val ip = infe.payloadStart
            val iv = data[ip].toInt() and 0xFF
            val flags = readU24BE(data, ip + 1)
            if (iv < 2) return null
            val itemId: Int
            var cursor = ip + 4
            if (iv == 2) {
                if (cursor + 8 > infe.end) return null
                itemId = readU16BE(data, cursor)
                cursor += 2
            } else {
                if (cursor + 10 > infe.end) return null
                itemId = readU32BE(data, cursor).toInt()
                cursor += 4
            }
            val protIndex = readU16BE(data, cursor)
            cursor += 2
            val itemType = readFourCC(data, cursor)
            cursor += 4
            val nameEnd = data.indexOfByte(0, cursor, infe.end)
            val itemName = if (nameEnd > cursor) {
                String(data, cursor, nameEnd - cursor, Charsets.UTF_8)
            } else {
                ""
            }
            entries.add(InfeEntry(itemId, protIndex, itemType, itemName, flags))
        }
        return entries
    }

    private fun parseIloc(data: ByteArray, box: Box): List<RawIlocEntry>? {
        var p = box.payloadStart
        if (box.end - p < 8) return null
        val version = data[p].toInt() and 0xFF
        p += 4

        val sizes0 = data[p++].toInt() and 0xFF
        val offsetSize = (sizes0 ushr 4) and 0x0F
        val lengthSize = sizes0 and 0x0F
        val sizes1 = data[p++].toInt() and 0xFF
        val baseOffsetSize = (sizes1 ushr 4) and 0x0F
        val indexSize = if (version == 1 || version == 2) (sizes1 and 0x0F) else 0

        val itemCount = if (version < 2) {
            if (p + 2 > box.end) return null
            readU16BE(data, p).also { p += 2 }
        } else {
            if (p + 4 > box.end) return null
            readU32BE(data, p).toInt().also { p += 4 }
        }

        val entries = mutableListOf<RawIlocEntry>()
        repeat(itemCount) {
            val itemId = if (version < 2) {
                if (p + 2 > box.end) return null
                readU16BE(data, p).also { p += 2 }
            } else {
                if (p + 4 > box.end) return null
                readU32BE(data, p).toInt().also { p += 4 }
            }

            var constructionMethod = 0
            if (version == 1 || version == 2) {
                if (p + 2 > box.end) return null
                constructionMethod = readU16BE(data, p) and 0x0F
                p += 2
            }

            if (p + 2 > box.end) return null
            p += 2

            val baseOffset = readSizedUInt(data, p, baseOffsetSize) ?: return null
            p += baseOffsetSize

            if (p + 2 > box.end) return null
            val extentCount = readU16BE(data, p)
            p += 2

            val extents = mutableListOf<RawExtent>()
            repeat(extentCount) {
                if ((version == 1 || version == 2) && indexSize > 0) {
                    p += indexSize
                }
                val extOffset = readSizedUInt(data, p, offsetSize) ?: return null
                p += offsetSize
                val extLength = readSizedUInt(data, p, lengthSize) ?: return null
                p += lengthSize
                extents.add(RawExtent(extOffset, extLength))
            }

            entries.add(RawIlocEntry(itemId, constructionMethod, baseOffset, extents))
        }
        return entries
    }

    private fun parseIref(data: ByteArray, box: Box): List<IrefEntry>? {
        val p = box.payloadStart
        if (box.end - p < 4) return null
        val version = data[p].toInt() and 0xFF
        val entries = mutableListOf<IrefEntry>()
        for (refBox in readBoxes(data, p + 4, box.end)) {
            var rp = refBox.payloadStart
            val fromId = if (version == 0) {
                if (rp + 2 > refBox.end) return null
                readU16BE(data, rp).also { rp += 2 }
            } else {
                if (rp + 4 > refBox.end) return null
                readU32BE(data, rp).toInt().also { rp += 4 }
            }
            if (rp + 2 > refBox.end) return null
            val refCount = readU16BE(data, rp)
            rp += 2
            val toIds = mutableListOf<Int>()
            repeat(refCount) {
                val toId = if (version == 0) {
                    if (rp + 2 > refBox.end) return null
                    readU16BE(data, rp).also { rp += 2 }
                } else {
                    if (rp + 4 > refBox.end) return null
                    readU32BE(data, rp).toInt().also { rp += 4 }
                }
                toIds.add(toId)
            }
            entries.add(IrefEntry(refBox.type, fromId, toIds))
        }
        return entries
    }

    private fun parseIpma(data: ByteArray, box: Box): List<IpmaEntry>? {
        var p = box.payloadStart
        if (box.end - p < 8) return null
        val version = data[p].toInt() and 0xFF
        val flags = readU24BE(data, p + 1)
        p += 4
        val entryCount = readU32BE(data, p).toInt()
        p += 4
        val longPropIndex = (flags and 1) != 0

        val entries = mutableListOf<IpmaEntry>()
        repeat(entryCount) {
            val itemId = if (version < 1) {
                if (p + 2 > box.end) return null
                readU16BE(data, p).also { p += 2 }
            } else {
                if (p + 4 > box.end) return null
                readU32BE(data, p).toInt().also { p += 4 }
            }
            if (p + 1 > box.end) return null
            val assocCount = data[p++].toInt() and 0xFF
            val assocs = mutableListOf<PropertyAssoc>()
            repeat(assocCount) {
                if (longPropIndex) {
                    if (p + 2 > box.end) return null
                    val raw = readU16BE(data, p)
                    p += 2
                    assocs.add(PropertyAssoc((raw and 0x8000) != 0, raw and 0x7FFF))
                } else {
                    if (p + 1 > box.end) return null
                    val raw = data[p++].toInt() and 0xFF
                    assocs.add(PropertyAssoc((raw and 0x80) != 0, raw and 0x7F))
                }
            }
            entries.add(IpmaEntry(itemId, assocs))
        }
        return entries
    }

    private fun buildFtypBox(majorBrand: String, minorVersion: Long, compatBrands: List<String>): ByteArray {
        val out = ByteArrayOutputStream()
        writeFourCC(out, majorBrand)
        writeU32BE(out, minorVersion)
        for (brand in compatBrands) {
            writeFourCC(out, brand)
        }
        return buildBox("ftyp", out.toByteArray())
    }

    private fun buildPitmBox(primaryItemId: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val version = if (primaryItemId > 0xFFFF) 1 else 0
        out.write(version)
        writeU24BE(out, 0)
        if (version == 0) writeU16BE(out, primaryItemId) else writeU32BE(out, primaryItemId.toLong())
        return buildBox("pitm", out.toByteArray())
    }

    private fun buildIinfBox(items: List<InfeEntry>): ByteArray {
        val out = ByteArrayOutputStream()
        val version = if (items.size > 0xFFFF) 1 else 0
        out.write(version)
        writeU24BE(out, 0)
        if (version == 0) writeU16BE(out, items.size) else writeU32BE(out, items.size.toLong())
        for (item in items) {
            val infe = ByteArrayOutputStream()
            val infeVersion = if (item.itemId > 0xFFFF) 3 else 2
            infe.write(infeVersion)
            writeU24BE(infe, item.flags)
            if (infeVersion == 2) writeU16BE(infe, item.itemId) else writeU32BE(infe, item.itemId.toLong())
            writeU16BE(infe, item.protectionIndex)
            writeFourCC(infe, item.itemType)
            if (item.itemName.isNotEmpty()) {
                infe.write(item.itemName.toByteArray(Charsets.UTF_8))
            }
            infe.write(0)
            out.write(buildBox("infe", infe.toByteArray()))
        }
        return buildBox("iinf", out.toByteArray())
    }

    private fun buildIlocBox(entries: List<IlocEntry>, mdatDataStartOffset: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val version = if (entries.any { it.itemId > 0xFFFF }) 2 else 0
        out.write(version)
        writeU24BE(out, 0)
        out.write(0x44)
        out.write(0x00)
        if (version < 2) writeU16BE(out, entries.size) else writeU32BE(out, entries.size.toLong())
        for (entry in entries) {
            if (version < 2) writeU16BE(out, entry.itemId) else writeU32BE(out, entry.itemId.toLong())
            if (version == 2) writeU16BE(out, 0)
            writeU16BE(out, 0)
            writeU16BE(out, 1)
            writeU32BE(out, mdatDataStartOffset + entry.relativeOffset)
            writeU32BE(out, entry.length)
        }
        return buildBox("iloc", out.toByteArray())
    }

    private fun buildIrefBox(refs: List<IrefEntry>): ByteArray {
        val out = ByteArrayOutputStream()
        val version = if (refs.any { it.fromItemId > 0xFFFF || it.toItemIds.any { t -> t > 0xFFFF } }) 1 else 0
        out.write(version)
        writeU24BE(out, 0)
        for (ref in refs) {
            val body = ByteArrayOutputStream()
            if (version == 0) writeU16BE(body, ref.fromItemId) else writeU32BE(body, ref.fromItemId.toLong())
            writeU16BE(body, ref.toItemIds.size)
            for (toId in ref.toItemIds) {
                if (version == 0) writeU16BE(body, toId) else writeU32BE(body, toId.toLong())
            }
            out.write(buildBox(ref.refType, body.toByteArray()))
        }
        return buildBox("iref", out.toByteArray())
    }

    private fun buildIspeProperty(width: Int, height: Int): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(0)
        writeU24BE(out, 0)
        writeU32BE(out, width.toLong())
        writeU32BE(out, height.toLong())
        return buildBox("ispe", out.toByteArray())
    }

    private fun buildPixiProperty(): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(0)
        writeU24BE(out, 0)
        out.write(3)
        out.write(8)
        out.write(8)
        out.write(8)
        return buildBox("pixi", out.toByteArray())
    }

    private fun buildIprpBox(ipcoBoxes: List<ByteArray>, ipmaEntries: List<IpmaEntry>): ByteArray {
        val ipcoBody = ByteArrayOutputStream()
        for (box in ipcoBoxes) {
            ipcoBody.write(box)
        }
        val ipcoBox = buildBox("ipco", ipcoBody.toByteArray())

        val ipmaBody = ByteArrayOutputStream()
        val version = if (ipmaEntries.any { it.itemId > 0xFFFF }) 1 else 0
        val longPropIndex = ipcoBoxes.size > 127
        val flags = if (longPropIndex) 1 else 0
        ipmaBody.write(version)
        writeU24BE(ipmaBody, flags)
        writeU32BE(ipmaBody, ipmaEntries.size.toLong())
        for (entry in ipmaEntries) {
            if (version == 0) writeU16BE(ipmaBody, entry.itemId) else writeU32BE(ipmaBody, entry.itemId.toLong())
            ipmaBody.write(entry.associations.size and 0xFF)
            for (assoc in entry.associations) {
                if (longPropIndex) {
                    val v = (if (assoc.essential) 0x8000 else 0) or (assoc.propertyIndex and 0x7FFF)
                    writeU16BE(ipmaBody, v)
                } else {
                    val v = (if (assoc.essential) 0x80 else 0) or (assoc.propertyIndex and 0x7F)
                    ipmaBody.write(v)
                }
            }
        }
        val ipmaBox = buildBox("ipma", ipmaBody.toByteArray())

        val iprpBody = ByteArrayOutputStream()
        iprpBody.write(ipcoBox)
        iprpBody.write(ipmaBox)
        return buildBox("iprp", iprpBody.toByteArray())
    }

    private fun buildAltrGroupBox(groupId: Int, entityIds: List<Int>): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(0)
        writeU24BE(out, 0)
        writeU32BE(out, groupId.toLong())
        writeU32BE(out, entityIds.size.toLong())
        for (id in entityIds) {
            writeU32BE(out, id.toLong())
        }
        return buildBox("altr", out.toByteArray())
    }

    private fun buildGrplBox(groupBoxes: List<ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        for (gb in groupBoxes) {
            out.write(gb)
        }
        return buildBox("grpl", out.toByteArray())
    }

    private fun buildMetaBox(
        hdlrBox: ByteArray,
        pitmBox: ByteArray,
        iinfBox: ByteArray,
        ilocBox: ByteArray,
        irefBox: ByteArray?,
        iprpBox: ByteArray,
        grplBox: ByteArray?
    ): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(0)
        writeU24BE(out, 0)
        out.write(hdlrBox)
        out.write(pitmBox)
        out.write(iinfBox)
        out.write(ilocBox)
        if (irefBox != null) out.write(irefBox)
        out.write(iprpBox)
        if (grplBox != null) out.write(grplBox)
        return buildBox("meta", out.toByteArray())
    }

    private fun buildBox(type: String, payload: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(8 + payload.size)
        writeU32BE(out, (8 + payload.size).toLong())
        writeFourCC(out, type)
        out.write(payload)
        return out.toByteArray()
    }

    private fun ByteArray.indexOfByte(value: Byte, fromIndex: Int, toIndex: Int): Int {
        for (i in fromIndex until toIndex) {
            if (this[i] == value) return i
        }
        return -1
    }

    private fun readFourCC(data: ByteArray, pos: Int): String =
        String(data, pos, 4, Charsets.ISO_8859_1)

    private fun writeFourCC(out: ByteArrayOutputStream, fourCC: String) {
        val bytes = fourCC.padEnd(4, ' ').take(4).toByteArray(Charsets.ISO_8859_1)
        out.write(bytes, 0, 4)
    }

    private fun readU16BE(data: ByteArray, pos: Int): Int =
        ((data[pos].toInt() and 0xFF) shl 8) or (data[pos + 1].toInt() and 0xFF)

    private fun readU24BE(data: ByteArray, pos: Int): Int =
        ((data[pos].toInt() and 0xFF) shl 16) or
            ((data[pos + 1].toInt() and 0xFF) shl 8) or
            (data[pos + 2].toInt() and 0xFF)

    private fun readU32BE(data: ByteArray, pos: Int): Long =
        ((data[pos].toLong() and 0xFF) shl 24) or
            ((data[pos + 1].toLong() and 0xFF) shl 16) or
            ((data[pos + 2].toLong() and 0xFF) shl 8) or
            (data[pos + 3].toLong() and 0xFF)

    private fun readU64BE(data: ByteArray, pos: Int): Long =
        (readU32BE(data, pos) shl 32) or readU32BE(data, pos + 4)

    private fun readSizedUInt(data: ByteArray, pos: Int, size: Int): Long? {
        if (pos + size > data.size) return null
        return when (size) {
            0 -> 0L
            4 -> readU32BE(data, pos)
            8 -> readU64BE(data, pos)
            else -> {
                var v = 0L
                for (i in 0 until size) {
                    v = (v shl 8) or (data[pos + i].toLong() and 0xFF)
                }
                v
            }
        }
    }

    private fun writeU16BE(out: ByteArrayOutputStream, value: Int) {
        out.write((value ushr 8) and 0xFF)
        out.write(value and 0xFF)
    }

    private fun writeU24BE(out: ByteArrayOutputStream, value: Int) {
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write(value and 0xFF)
    }

    private fun writeU32BE(out: ByteArrayOutputStream, value: Long) {
        out.write(((value ushr 24) and 0xFF).toInt())
        out.write(((value ushr 16) and 0xFF).toInt())
        out.write(((value ushr 8) and 0xFF).toInt())
        out.write((value and 0xFF).toInt())
    }
}
