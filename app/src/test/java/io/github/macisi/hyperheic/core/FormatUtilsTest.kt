package io.github.macisi.hyperheic.core

import io.github.macisi.hyperheic.model.ConversionSettings
import io.github.macisi.hyperheic.model.ResolutionPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatUtilsTest {

    @Test
    fun formatsBytesKbMbGb() {
        assertEquals("512 B", FormatUtils.formatSize(512L))
        assertEquals("4 KB", FormatUtils.formatSize(4L * 1024L))
        assertEquals("12.5 MB", FormatUtils.formatSize((12.5 * 1024 * 1024).toLong()))
        assertEquals("1.25 GB", FormatUtils.formatSize((1.25 * 1024 * 1024 * 1024).toLong()))
    }

    @Test
    fun formatsPercentAndMegapixels() {
        assertEquals("72%", FormatUtils.formatPercent(72))
        assertEquals("50.3 MP", FormatUtils.formatMegapixels(6144, 8192))
        assertEquals("--", FormatUtils.formatMegapixels(0, 0))
    }

    @Test
    fun estimatesOutputSmallerFor4KThanOriginalAndLowerQuality() {
        val origBytes = 32L * 1024L * 1024L
        val est4kQ90 = FormatUtils.estimateHeicOutputBytes(
            sizeBytes = origBytes,
            width = 6144,
            height = 8192,
            settings = ConversionSettings(resolutionPreset = ResolutionPreset.TARGET_4K, quality = 90)
        )
        val estOrigQ90 = FormatUtils.estimateHeicOutputBytes(
            sizeBytes = origBytes,
            width = 6144,
            height = 8192,
            settings = ConversionSettings(resolutionPreset = ResolutionPreset.ORIGINAL, quality = 90)
        )
        val est4kQ75 = FormatUtils.estimateHeicOutputBytes(
            sizeBytes = origBytes,
            width = 6144,
            height = 8192,
            settings = ConversionSettings(resolutionPreset = ResolutionPreset.TARGET_4K, quality = 75)
        )

        assertTrue(est4kQ90 > 0L)
        assertTrue(est4kQ90 < estOrigQ90)
        assertTrue(est4kQ75 < est4kQ90)
        assertTrue(estOrigQ90 < origBytes)
    }
}
