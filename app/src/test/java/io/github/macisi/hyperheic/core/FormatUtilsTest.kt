package io.github.macisi.hyperheic.core

import io.github.macisi.hyperheic.model.ConversionSettings
import io.github.macisi.hyperheic.model.OutputFormat
import io.github.macisi.hyperheic.model.QualityScenario
import io.github.macisi.hyperheic.model.ResolutionPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun formatsPercentMegapixelsAndQualityMetrics() {
        assertEquals("72%", FormatUtils.formatPercent(72))
        assertEquals("50.3 MP", FormatUtils.formatMegapixels(6144, 8192))
        assertEquals("--", FormatUtils.formatMegapixels(0, 0))
        assertEquals("43.2 dB", FormatUtils.formatPsnr(43.24))
        assertEquals("0.986", FormatUtils.formatSsim(0.9861))
    }

    @Test
    fun estimatesOutputSmallerFor4KAvifAndLowerQuality() {
        val origBytes = 32L * 1024L * 1024L
        val est4kHeic = FormatUtils.estimateHeicOutputBytes(
            sizeBytes = origBytes,
            width = 6144,
            height = 8192,
            settings = ConversionSettings(
                resolutionPreset = ResolutionPreset.TARGET_4K,
                quality = 90,
                outputFormat = OutputFormat.HEIC
            )
        )
        val est4kAvif = FormatUtils.estimateHeicOutputBytes(
            sizeBytes = origBytes,
            width = 6144,
            height = 8192,
            settings = ConversionSettings(
                resolutionPreset = ResolutionPreset.TARGET_4K,
                quality = 90,
                outputFormat = OutputFormat.AVIF_10BIT
            )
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

        assertTrue(est4kHeic > 0L)
        assertTrue(est4kAvif < est4kHeic)
        assertTrue(est4kHeic < estOrigQ90)
        assertTrue(est4kQ75 < est4kHeic)
        assertTrue(estOrigQ90 < origBytes)
    }

    @Test
    fun qualityScenariosRoundTripCleanly() {
        val base = ConversionSettings()
        for (scenario in QualityScenario.entries) {
            val applied = base.applyScenario(scenario)
            assertEquals(scenario, applied.detectScenario())
        }
        val custom = base.copy(quality = 87)
        assertNull(custom.detectScenario())
    }
}
