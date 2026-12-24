package io.github.macisi.hyperheic.core

import io.github.macisi.hyperheic.model.ResolutionPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResolutionCalculatorTest {

    @Test
    fun landscape8KTo4K() {
        val (w, h) = ResolutionCalculator.calculateTargetSize(8192, 6144, ResolutionPreset.TARGET_4K)
        assertEquals(4096, w)
        assertEquals(3072, h)
    }

    @Test
    fun portrait8KTo4K() {
        val (w, h) = ResolutionCalculator.calculateTargetSize(6144, 8192, ResolutionPreset.TARGET_4K)
        assertEquals(3072, w)
        assertEquals(4096, h)
    }

    @Test
    fun oddDimensionsRoundedToEven() {
        val (w, h) = ResolutionCalculator.calculateTargetSize(8191, 4607, ResolutionPreset.TARGET_4K)
        assertEquals(0, w % 2)
        assertEquals(0, h % 2)
        assertEquals(4096, w)
    }

    @Test
    fun neverUpscalesWhenSmallerThanTarget() {
        val (w, h) = ResolutionCalculator.calculateTargetSize(3000, 2000, ResolutionPreset.TARGET_4K)
        assertEquals(3000, w)
        assertEquals(2000, h)
    }

    @Test
    fun halfScaleSnapsToEven() {
        val (w, h) = ResolutionCalculator.calculateTargetSize(8001, 6001, ResolutionPreset.HALF_SCALE)
        assertEquals(4000, w)
        assertEquals(3000, h)
    }

    @Test
    fun originalPresetKeepsSizeEven() {
        val (w, h) = ResolutionCalculator.calculateTargetSize(4001, 3001, ResolutionPreset.ORIGINAL)
        assertEquals(4000, w)
        assertEquals(3000, h)
    }

    @Test
    fun customLongEdgeClampedAndScales() {
        val (w, h) = ResolutionCalculator.calculateTargetSize(8000, 4000, ResolutionPreset.CUSTOM, 2048)
        assertEquals(2048, w)
        assertEquals(1024, h)

        val (minW, minH) = ResolutionCalculator.calculateTargetSize(1000, 1000, ResolutionPreset.CUSTOM, 100)
        assertEquals(512, minW)
        assertEquals(512, minH)
        assertTrue(minW % 2 == 0)
    }
}
