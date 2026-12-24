package io.github.macisi.hyperheic.core

import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * Encodes an ISO/IEC 21496-1 gain map metadata payload wrapped with the
 * HEIF `tmap` derived-image-item version byte (0).
 */
object Iso21496MetadataEncoder {
    const val RATIONAL_DENOMINATOR = 1_000_000
    private val LN2 = ln(2.0)

    data class GainmapParams(
        val ratioMin: FloatArray,
        val ratioMax: FloatArray,
        val gamma: FloatArray,
        val epsilonSdr: FloatArray,
        val epsilonHdr: FloatArray,
        val minDisplayRatioForHdrTransition: Float,
        val displayRatioForFullHdr: Float,
        val isMultichannel: Boolean
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is GainmapParams) return false
            return ratioMin.contentEquals(other.ratioMin) &&
                ratioMax.contentEquals(other.ratioMax) &&
                gamma.contentEquals(other.gamma) &&
                epsilonSdr.contentEquals(other.epsilonSdr) &&
                epsilonHdr.contentEquals(other.epsilonHdr) &&
                minDisplayRatioForHdrTransition == other.minDisplayRatioForHdrTransition &&
                displayRatioForFullHdr == other.displayRatioForFullHdr &&
                isMultichannel == other.isMultichannel
        }

        override fun hashCode(): Int {
            var result = ratioMin.contentHashCode()
            result = 31 * result + ratioMax.contentHashCode()
            result = 31 * result + gamma.contentHashCode()
            result = 31 * result + epsilonSdr.contentHashCode()
            result = 31 * result + epsilonHdr.contentHashCode()
            result = 31 * result + minDisplayRatioForHdrTransition.hashCode()
            result = 31 * result + displayRatioForFullHdr.hashCode()
            result = 31 * result + isMultichannel.hashCode()
            return result
        }
    }

    fun isMultichannel(
        ratioMin: FloatArray,
        ratioMax: FloatArray,
        gamma: FloatArray,
        epsilonSdr: FloatArray,
        epsilonHdr: FloatArray
    ): Boolean {
        return !allEqual(ratioMin) ||
            !allEqual(ratioMax) ||
            !allEqual(gamma) ||
            !allEqual(epsilonSdr) ||
            !allEqual(epsilonHdr)
    }

    fun encodeTmapPayload(params: GainmapParams): ByteArray {
        val out = ByteArrayOutputStream(160)

        out.write(0)
        writeU16BE(out, 0)
        writeU16BE(out, 0)

        var flags = 0x40
        if (params.isMultichannel) {
            flags = flags or 0x80
        }
        out.write(flags)

        writeUnsignedRationalBE(out, max(0.0, safeLog2(params.minDisplayRatioForHdrTransition)))
        writeUnsignedRationalBE(out, max(0.0, safeLog2(params.displayRatioForFullHdr)))

        val channelCount = if (params.isMultichannel) 3 else 1
        for (c in 0 until channelCount) {
            val minLog2 = safeLog2(params.ratioMin.getOrElse(c) { params.ratioMin.firstOrNull() ?: 1f })
            val maxLog2 = safeLog2(params.ratioMax.getOrElse(c) { params.ratioMax.firstOrNull() ?: 1f })
            val gammaVal = params.gamma.getOrElse(c) { params.gamma.firstOrNull() ?: 1f }
                .toDouble()
                .let { if (it.isFinite() && it > 0.0) it else 1.0 }
            val baseOffset = params.epsilonSdr.getOrElse(c) { params.epsilonSdr.firstOrNull() ?: 0f }
                .toDouble()
                .let { if (it.isFinite()) it else 0.0 }
            val altOffset = params.epsilonHdr.getOrElse(c) { params.epsilonHdr.firstOrNull() ?: 0f }
                .toDouble()
                .let { if (it.isFinite()) it else 0.0 }

            writeSignedRationalBE(out, minLog2)
            writeSignedRationalBE(out, maxLog2)
            writeUnsignedRationalBE(out, gammaVal)
            writeSignedRationalBE(out, baseOffset)
            writeSignedRationalBE(out, altOffset)
        }

        return out.toByteArray()
    }

    private fun safeLog2(value: Float): Double {
        if (!value.isFinite() || value <= 0f) return 0.0
        return ln(value.toDouble()) / LN2
    }

    private fun allEqual(arr: FloatArray): Boolean {
        if (arr.size <= 1) return true
        val first = arr[0]
        return arr.all { abs(it - first) < 1e-6f }
    }

    private fun writeU16BE(out: ByteArrayOutputStream, value: Int) {
        out.write((value ushr 8) and 0xFF)
        out.write(value and 0xFF)
    }

    private fun writeU32BE(out: ByteArrayOutputStream, value: Long) {
        out.write(((value ushr 24) and 0xFF).toInt())
        out.write(((value ushr 16) and 0xFF).toInt())
        out.write(((value ushr 8) and 0xFF).toInt())
        out.write((value and 0xFF).toInt())
    }

    private fun writeS32BE(out: ByteArrayOutputStream, value: Int) {
        out.write((value ushr 24) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write(value and 0xFF)
    }

    private fun writeUnsignedRationalBE(out: ByteArrayOutputStream, value: Double) {
        val clamped = if (value.isFinite() && value > 0.0) value else 0.0
        val numerator = (clamped * RATIONAL_DENOMINATOR).roundToLong().coerceIn(0L, 0xFFFF_FFFFL)
        writeU32BE(out, numerator)
        writeU32BE(out, RATIONAL_DENOMINATOR.toLong())
    }

    private fun writeSignedRationalBE(out: ByteArrayOutputStream, value: Double) {
        val clamped = if (value.isFinite()) value else 0.0
        val numerator = (clamped * RATIONAL_DENOMINATOR).roundToLong()
            .coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong())
            .toInt()
        writeS32BE(out, numerator)
        writeU32BE(out, RATIONAL_DENOMINATOR.toLong())
    }
}
