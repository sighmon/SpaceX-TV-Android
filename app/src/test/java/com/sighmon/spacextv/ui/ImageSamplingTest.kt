package com.sighmon.spacextv.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageSamplingTest {
    @Test fun ordinaryImagesUseOneRatherThanTheOptionsZeroDefault() {
        assertEquals(1, imageSampleSize(1200, 800))
        assertEquals(1, imageSampleSize(3840, 2160))
    }

    @Test fun largeLandscapeAndPortraitImagesAreDownsampled() {
        assertEquals(2, imageSampleSize(7680, 4320))
        assertEquals(2, imageSampleSize(4320, 7680))
        assertEquals(4, imageSampleSize(12000, 8000))
    }

    @Test fun extremeDimensionsRemainPositiveAndBounded() {
        val sample = imageSampleSize(Int.MAX_VALUE, Int.MAX_VALUE)
        assertTrue(sample > 0)
        assertTrue(Int.MAX_VALUE / sample <= 3840)
    }
}
