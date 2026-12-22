package com.yunsvoid.schedulewidget

import com.yunsvoid.schedulewidget.data.WidgetBackgroundImage
import org.junit.Assert.assertEquals
import org.junit.Test

class BackgroundImageTest {

    @Test
    fun sampleSizeBringsLargeImagesNearStoredWidth() {
        // 4000px photo -> sample 4 -> 1000px, then exact-scale to 720.
        assertEquals(4, WidgetBackgroundImage.calculateSampleSize(4000, 720))
        assertEquals(2, WidgetBackgroundImage.calculateSampleSize(2000, 720))
        assertEquals(1, WidgetBackgroundImage.calculateSampleSize(1080, 720))
        assertEquals(1, WidgetBackgroundImage.calculateSampleSize(720, 720))
        assertEquals(1, WidgetBackgroundImage.calculateSampleSize(100, 720))
    }
}
