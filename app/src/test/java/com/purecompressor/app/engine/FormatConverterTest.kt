package com.purecompressor.app.engine

import com.purecompressor.app.data.OutputImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatConverterTest {

    @Test
    fun resolveImageFormat_usesMimeFirstThenExtension() {
        assertEquals(
            OutputImageFormat.PNG,
            PhotoCompressionMath.resolveImageFormatFromMimeOrName("image/png", "photo.jpg"),
        )
        assertEquals(
            OutputImageFormat.WEBP,
            PhotoCompressionMath.resolveImageFormatFromMimeOrName("image/webp", "pic.bin"),
        )
        assertEquals(
            OutputImageFormat.JPG,
            PhotoCompressionMath.resolveImageFormatFromMimeOrName("image/jpeg", "IMG_001.JPEG"),
        )
        assertEquals(
            OutputImageFormat.PNG,
            PhotoCompressionMath.resolveImageFormatFromMimeOrName(null, "screenshot.PNG"),
        )
        assertEquals(
            OutputImageFormat.WEBP,
            PhotoCompressionMath.resolveImageFormatFromMimeOrName("", "sticker.webp"),
        )
        assertEquals(
            OutputImageFormat.JPG,
            PhotoCompressionMath.resolveImageFormatFromMimeOrName(null, "unknown_file"),
        )
    }

    @Test
    fun outputImageFormat_lossyFlagsMatchSpec() {
        assertTrue(OutputImageFormat.JPG.isLossy)
        assertTrue(OutputImageFormat.WEBP.isLossy)
        assertFalse(OutputImageFormat.PNG.isLossy)
        assertEquals("jpg", OutputImageFormat.JPG.extension)
        assertEquals("png", OutputImageFormat.PNG.extension)
        assertEquals("webp", OutputImageFormat.WEBP.extension)
    }

    @Test
    fun buildOutputFileName_sanitizesAndAvoidsDoubleExtension() {
        assertEquals(
            "vacation_2026_compressed.jpg",
            PhotoCompressionMath.buildOutputFileName("vacation_2026.HEIC", "compressed", "jpg"),
        )
        assertEquals(
            "my_shot_converted.webp",
            PhotoCompressionMath.buildOutputFileName("my:shot.png", "converted", ".WEBP"),
        )
        assertEquals(
            "clip_720p.mp4",
            PhotoCompressionMath.buildOutputFileName("clip.mov", "720p", "mp4"),
        )
        assertEquals(
            "media_compressed.png",
            PhotoCompressionMath.buildOutputFileName("", "compressed", "png"),
        )
    }
}
