package com.purecompressor.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TargetSizeScaleTest {

    @Test
    fun stopsStartAt50KbAndEndAt5MbMonotonically() {
        assertEquals(50, TargetSizeScale.kbAt(0))
        assertEquals(5120, TargetSizeScale.kbAt(TargetSizeScale.maxIndex))
        for (i in 1..TargetSizeScale.maxIndex) {
            assertTrue(TargetSizeScale.kbAt(i) > TargetSizeScale.kbAt(i - 1))
        }
    }

    @Test
    fun defaultAndPresetsMapExactly() {
        assertEquals(500 * 1024L, TargetSizeScale.bytesAt(TargetSizeScale.defaultIndex))
        assertEquals(200, TargetSizeScale.kbAt(TargetSizeScale.nearestIndexForKb(200)))
        assertEquals(500, TargetSizeScale.kbAt(TargetSizeScale.nearestIndexForKb(500)))
        assertEquals(1024, TargetSizeScale.kbAt(TargetSizeScale.nearestIndexForKb(1024)))
        assertEquals(2048, TargetSizeScale.kbAt(TargetSizeScale.nearestIndexForKb(2048)))
    }
}
