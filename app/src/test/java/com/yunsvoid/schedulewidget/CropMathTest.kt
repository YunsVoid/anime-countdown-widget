package com.yunsvoid.schedulewidget

import com.yunsvoid.schedulewidget.domain.CropMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CropMathTest {

    // Long portrait image 720x2160 into a 2:1 frame 640x320.
    @Test
    fun longImageCenterCrop() {
        val r = CropMath.cropRect(720, 2160, 640f, 320f, 1f, 0f, 0f)
        assertEquals(720, r.width)
        assertEquals(360, r.height)
        assertEquals(0, r.left)
        assertEquals((2160 - 360) / 2, r.top)
    }

    @Test
    fun longImageDragToTopAndBottom() {
        // Drag image down as far as allowed -> frame shows the top.
        val (_, maxY) = CropMath.clampOffset(0f, 100000f, 720, 2160, 640f, 320f, 1f)
        val top = CropMath.cropRect(720, 2160, 640f, 320f, 1f, 0f, maxY)
        assertEquals(0, top.top)
        // Drag up -> frame shows the bottom.
        val bottom = CropMath.cropRect(720, 2160, 640f, 320f, 1f, 0f, -maxY)
        assertEquals(2160 - 360, bottom.top)
    }

    @Test
    fun wideImageDragLeftRight() {
        // 2160x720 into 640x320 frame: cover height matches, width overflows.
        val (maxX, _) = CropMath.clampOffset(100000f, 0f, 2160, 720, 640f, 320f, 1f)
        val left = CropMath.cropRect(2160, 720, 640f, 320f, 1f, maxX, 0f)
        assertEquals(0, left.left)
        assertEquals(1440, left.width)
        val right = CropMath.cropRect(2160, 720, 640f, 320f, 1f, -maxX, 0f)
        assertEquals(2160 - 1440, right.left)
    }

    @Test
    fun zoomShrinksCropAndStaysInside() {
        val r = CropMath.cropRect(720, 2160, 640f, 320f, 2f, 0f, 0f)
        assertEquals(360, r.width)
        assertEquals(180, r.height)
        assertTrue(r.left >= 0 && r.left + r.width <= 720)
        assertTrue(r.top >= 0 && r.top + r.height <= 2160)
    }

    @Test
    fun offsetClampPreventsEmptyEdges() {
        val (x, y) = CropMath.clampOffset(9999f, -9999f, 1000, 1000, 640f, 320f, 1f)
        // Square image covering 640x320: width exact (no x slack),
        // height 640 vs frame 320 -> y slack 160.
        assertEquals(0f, x, 0.001f)
        assertEquals(-160f, y, 0.001f)
    }

    @Test
    fun scaleClamp() {
        assertEquals(1f, CropMath.clampScale(0.2f), 0.001f)
        assertEquals(CropMath.MAX_SCALE, CropMath.clampScale(99f), 0.001f)
    }

    @Test
    fun squareFrameOnLongImage() {
        val r = CropMath.cropRect(720, 2160, 400f, 400f, 1f, 0f, 0f)
        assertEquals(720, r.width)
        assertEquals(720, r.height)
    }
}
