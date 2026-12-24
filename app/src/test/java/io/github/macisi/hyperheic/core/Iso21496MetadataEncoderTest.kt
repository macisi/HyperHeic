package io.github.macisi.hyperheic.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class Iso21496MetadataEncoderTest {

    @Test
    fun singleChannelPayloadLayoutMatchesSpec() {
        val params = Iso21496MetadataEncoder.GainmapParams(
            ratioMin = floatArrayOf(1f, 1f, 1f),
            ratioMax = floatArrayOf(4f, 4f, 4f),
            gamma = floatArrayOf(1f, 1f, 1f),
            epsilonSdr = floatArrayOf(0f, 0f, 0f),
            epsilonHdr = floatArrayOf(0f, 0f, 0f),
            minDisplayRatioForHdrTransition = 1f,
            displayRatioForFullHdr = 4f,
            isMultichannel = false
        )
        assertFalse(
            Iso21496MetadataEncoder.isMultichannel(
                params.ratioMin, params.ratioMax, params.gamma, params.epsilonSdr, params.epsilonHdr
            )
        )

        val payload = Iso21496MetadataEncoder.encodeTmapPayload(params)
        assertEquals(62, payload.size)

        val bb = ByteBuffer.wrap(payload).order(ByteOrder.BIG_ENDIAN)
        assertEquals(0, bb.get().toInt() and 0xFF)
        assertEquals(0, bb.short.toInt() and 0xFFFF)
        assertEquals(0, bb.short.toInt() and 0xFFFF)
        assertEquals(0x40, bb.get().toInt() and 0xFF)
        assertEquals(0, bb.int)
        assertEquals(Iso21496MetadataEncoder.RATIONAL_DENOMINATOR, bb.int)
        assertEquals(2 * Iso21496MetadataEncoder.RATIONAL_DENOMINATOR, bb.int)
        assertEquals(Iso21496MetadataEncoder.RATIONAL_DENOMINATOR, bb.int)
    }

    @Test
    fun multichannelPayloadEncodesThreeChannelBlocks() {
        val ratioMin = floatArrayOf(0.5f, 1f, 2f)
        val ratioMax = floatArrayOf(4f, 4f, 8f)
        val gamma = floatArrayOf(1f, 1f, 1f)
        val eps = floatArrayOf(0f, 0f, 0f)
        assertTrue(Iso21496MetadataEncoder.isMultichannel(ratioMin, ratioMax, gamma, eps, eps))

        val payload = Iso21496MetadataEncoder.encodeTmapPayload(
            Iso21496MetadataEncoder.GainmapParams(
                ratioMin = ratioMin,
                ratioMax = ratioMax,
                gamma = gamma,
                epsilonSdr = eps,
                epsilonHdr = eps,
                minDisplayRatioForHdrTransition = 1f,
                displayRatioForFullHdr = 8f,
                isMultichannel = true
            )
        )
        assertEquals(142, payload.size)
        val bb = ByteBuffer.wrap(payload).order(ByteOrder.BIG_ENDIAN)
        bb.position(5)
        assertEquals(0xC0, bb.get().toInt() and 0xFF)
        bb.position(22)
        assertEquals(-Iso21496MetadataEncoder.RATIONAL_DENOMINATOR, bb.int)
    }
}
