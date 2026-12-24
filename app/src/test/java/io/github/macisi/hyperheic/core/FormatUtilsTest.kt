package io.github.macisi.hyperheic.core

import org.junit.Assert.assertEquals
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
    fun formatsPercent() {
        assertEquals("72%", FormatUtils.formatPercent(72))
    }
}
