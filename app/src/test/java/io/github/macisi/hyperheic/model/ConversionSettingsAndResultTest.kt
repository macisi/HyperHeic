package io.github.macisi.hyperheic.model

import android.net.TestUri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversionSettingsAndResultTest {

    @Test
    fun `applyScenario and detectScenario round-trip for all three scenarios`() {
        val base = ConversionSettings()

        val qualityFirst = base.applyScenario(QualityScenario.QUALITY_FIRST)
        assertEquals(ResolutionPreset.ORIGINAL, qualityFirst.resolutionPreset)
        assertEquals(92, qualityFirst.quality)
        assertEquals(EncoderMode.HARDWARE_FAST, qualityFirst.encoderMode)
        assertEquals(OutputFormat.HEIC, qualityFirst.outputFormat)
        assertEquals(QualityScenario.QUALITY_FIRST, qualityFirst.detectScenario())

        val balanced = base.applyScenario(QualityScenario.BALANCED)
        assertEquals(ResolutionPreset.TARGET_4K, balanced.resolutionPreset)
        assertEquals(90, balanced.quality)
        assertEquals(EncoderMode.HARDWARE_FAST, balanced.encoderMode)
        assertEquals(QualityScenario.BALANCED, balanced.detectScenario())

        val compact = base.applyScenario(QualityScenario.COMPACT)
        assertEquals(ResolutionPreset.TARGET_4K, compact.resolutionPreset)
        assertEquals(82, compact.quality)
        assertEquals(EncoderMode.HARDWARE_FAST, compact.encoderMode)
        assertEquals(QualityScenario.COMPACT, compact.detectScenario())
    }

    @Test
    fun `detectScenario returns null for custom encoder, format, or quality`() {
        val qualityFirst = ConversionSettings().applyScenario(QualityScenario.QUALITY_FIRST)
        assertNull(qualityFirst.copy(encoderMode = EncoderMode.SOFTWARE_HQ).detectScenario())
        assertNull(qualityFirst.copy(outputFormat = OutputFormat.AVIF_10BIT).detectScenario())
        assertNull(qualityFirst.copy(quality = 95).detectScenario())
    }

    @Test
    fun `batch summary excludes skippedLargerOutput from failures, savings, and trash list`() {
        val smallSrc = PhotoItem(
            id = 1L,
            uri = TestUri("content://media/external/images/media/1"),
            displayName = "small.jpg",
            relativePath = "DCIM/Camera/",
            width = 4000,
            height = 3000,
            sizeBytes = 1_000_000L,
            dateTakenMs = 1000L,
            dateModifiedSec = 1L,
            mimeType = "image/jpeg"
        )
        val largeSrc = PhotoItem(
            id = 2L,
            uri = TestUri("content://media/external/images/media/2"),
            displayName = "large.jpg",
            relativePath = "DCIM/Camera/",
            width = 8192,
            height = 6144,
            sizeBytes = 10_000_000L,
            dateTakenMs = 2000L,
            dateModifiedSec = 2L,
            mimeType = "image/jpeg"
        )

        val skippedResult = ItemConversionResult(
            source = smallSrc,
            success = false,
            outputSizeBytes = 1_150_000L,
            skippedLargerOutput = true,
            errorMessage = "Output >= original"
        )
        val okResult = ItemConversionResult(
            source = largeSrc,
            success = true,
            outputUri = TestUri("content://media/external/images/media/3"),
            outputSizeBytes = 1_500_000L
        )

        val summary = BatchConversionSummary(
            results = listOf(skippedResult, okResult),
            cancelled = false
        )

        assertEquals(1, summary.succeededCount)
        assertEquals(1, summary.skippedLargerCount)
        assertEquals(0, summary.skippedMotionCount)
        assertEquals(0, summary.failedCount)
        assertEquals(10_000_000L, summary.originalBytes)
        assertEquals(1_500_000L, summary.outputBytes)
        assertEquals(8_500_000L, summary.savedBytes)
        assertEquals(listOf(largeSrc.uri), summary.succeededSourceUris)
        assertFalse(summary.succeededSourceUris.contains(smallSrc.uri))
        assertTrue(skippedResult.skippedLargerOutput)
    }
}
