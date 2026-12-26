package com.purecompressor.app.engine

import com.purecompressor.app.data.SizeUnit
import com.purecompressor.app.data.VideoPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoCompressionMathTest {

    @Test
    fun binarySearch_returnsHighestQualityWithinTarget() {
        // Synthetic monotonic encoder: size = quality * 1000 bytes
        val result = PhotoCompressionMath.findBestQualityForTarget(
            targetBytes = 57_500L,
            minQuality = 10,
            maxQuality = 95,
        ) { q -> q * 1_000 }

        assertTrue(result.metTarget)
        assertEquals(57, result.quality)
        assertEquals(57_000, result.byteSize)
    }

    @Test
    fun binarySearch_returnsMaxWhenAlreadyUnderTarget() {
        val result = PhotoCompressionMath.findBestQualityForTarget(
            targetBytes = 200_000L,
            minQuality = 10,
            maxQuality = 95,
        ) { q -> q * 1_000 }

        assertTrue(result.metTarget)
        assertEquals(95, result.quality)
        assertEquals(95_000, result.byteSize)
    }

    @Test
    fun binarySearch_flagsUnmetWhenEvenMinQualityExceedsTarget() {
        val result = PhotoCompressionMath.findBestQualityForTarget(
            targetBytes = 5_000L,
            minQuality = 10,
            maxQuality = 95,
        ) { q -> q * 1_000 }

        assertFalse(result.metTarget)
        assertEquals(10, result.quality)
        assertEquals(10_000, result.byteSize)
    }

    @Test
    fun computeScaledDimensions_preservesAspectAndEvenNumbers() {
        val dims = PhotoCompressionMath.computeScaledDimensions(
            width = 4000,
            height = 3000,
            scaleFactor = 0.5,
        )
        assertEquals(2000, dims.width)
        assertEquals(1500, dims.height)
        assertEquals(0, dims.width % 2)
        assertEquals(0, dims.height % 2)
    }

    @Test
    fun computeScaledDimensions_neverUpscalesOrDropsBelowFloor() {
        val same = PhotoCompressionMath.computeScaledDimensions(800, 600, 1.5)
        assertEquals(800, same.width)
        assertEquals(600, same.height)

        val floored = PhotoCompressionMath.computeScaledDimensions(
            width = 1000,
            height = 500,
            scaleFactor = 0.1,
            minDimension = 240,
        )
        assertTrue(floored.height >= 240)
        assertEquals(0, floored.width % 2)
        assertEquals(0, floored.height % 2)
    }

    @Test
    fun parseTargetSizeBytes_handlesKbMbDecimalsAndInvalid() {
        assertEquals(512_000L, PhotoCompressionMath.parseTargetSizeBytes("500", SizeUnit.KB))
        assertEquals(1_572_864L, PhotoCompressionMath.parseTargetSizeBytes("1.5", SizeUnit.MB))
        assertEquals(1_572_864L, PhotoCompressionMath.parseTargetSizeBytes("1,5", SizeUnit.MB))
        assertNull(PhotoCompressionMath.parseTargetSizeBytes("", SizeUnit.KB))
        assertNull(PhotoCompressionMath.parseTargetSizeBytes("0", SizeUnit.MB))
        assertNull(PhotoCompressionMath.parseTargetSizeBytes("-5", SizeUnit.KB))
        assertNull(PhotoCompressionMath.parseTargetSizeBytes("abc", SizeUnit.KB))
    }

    @Test
    fun exifOrientationToTransform_mapsAllStandardCases() {
        assertTrue(PhotoCompressionMath.exifOrientationToTransform(1).isIdentity)
        val rot90 = PhotoCompressionMath.exifOrientationToTransform(6)
        assertEquals(90f, rot90.rotationDegrees, 0.001f)
        assertFalse(rot90.flipHorizontal)

        val rot180 = PhotoCompressionMath.exifOrientationToTransform(3)
        assertEquals(180f, rot180.rotationDegrees, 0.001f)

        val rot270 = PhotoCompressionMath.exifOrientationToTransform(8)
        assertEquals(270f, rot270.rotationDegrees, 0.001f)

        val flipH = PhotoCompressionMath.exifOrientationToTransform(2)
        assertTrue(flipH.flipHorizontal)
    }

    @Test
    fun effectiveVideoBitrate_capsBelowLowerSourceBitrate() {
        assertEquals(
            VideoPreset.BALANCED.targetBitrateBps,
            PhotoCompressionMath.effectiveVideoBitrate(VideoPreset.BALANCED, 12_000_000),
        )
        assertEquals(
            1_700_000,
            PhotoCompressionMath.effectiveVideoBitrate(VideoPreset.BALANCED, 2_000_000),
        )
        assertEquals(
            VideoPreset.MESSENGER.targetBitrateBps,
            PhotoCompressionMath.effectiveVideoBitrate(VideoPreset.MESSENGER, null),
        )
    }

    @Test
    fun formatBytesAndSavedPercent_behaveCorrectly() {
        assertEquals("0 B", PhotoCompressionMath.formatBytes(0L))
        assertEquals("1.5 KB", PhotoCompressionMath.formatBytes(1536L))
        assertEquals("2.00 MB", PhotoCompressionMath.formatBytes(2L * 1024L * 1024L))
        assertEquals(60, PhotoCompressionMath.savedPercent(1000L, 400L))
        assertEquals(0, PhotoCompressionMath.savedPercent(1000L, 1200L))
    }
}
