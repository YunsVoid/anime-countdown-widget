package com.yunsvoid.schedulewidget.domain

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Pixel rectangle inside a bitmap. */
data class CropRectPx(val left: Int, val top: Int, val width: Int, val height: Int)

/**
 * Geometry for the background crop screen.
 *
 * The image is shown "cover" style inside a fixed frame: at scale 1
 * it exactly covers the frame; the user can pinch to zoom in and
 * drag to choose which part of a long/wide image the widget shows.
 * [offsetX]/[offsetY] are the image center's displacement from the
 * frame center, in frame pixels.
 */
object CropMath {

    const val MAX_SCALE = 4f

    /** Display size of the image at scale 1 (just covering the frame). */
    fun coverSize(imageW: Int, imageH: Int, frameW: Float, frameH: Float): Pair<Float, Float> {
        val s = max(frameW / imageW, frameH / imageH)
        return imageW * s to imageH * s
    }

    fun clampScale(scale: Float): Float = scale.coerceIn(1f, MAX_SCALE)

    /**
     * Clamp the center offset so the image always covers the frame
     * (no empty edges ever show).
     */
    fun clampOffset(
        offsetX: Float, offsetY: Float,
        imageW: Int, imageH: Int,
        frameW: Float, frameH: Float,
        scale: Float
    ): Pair<Float, Float> {
        val (coverW, coverH) = coverSize(imageW, imageH, frameW, frameH)
        val dispW = coverW * scale
        val dispH = coverH * scale
        val maxX = max(0f, (dispW - frameW) / 2f)
        val maxY = max(0f, (dispH - frameH) / 2f)
        return offsetX.coerceIn(-maxX, maxX) to offsetY.coerceIn(-maxY, maxY)
    }

    /**
     * The bitmap region currently inside the frame.
     * Assumes scale/offset already clamped.
     */
    fun cropRect(
        imageW: Int, imageH: Int,
        frameW: Float, frameH: Float,
        scale: Float,
        offsetX: Float, offsetY: Float
    ): CropRectPx {
        val (coverW, _) = coverSize(imageW, imageH, frameW, frameH)
        val dispScale = coverW * scale / imageW // display px per bitmap px
        val cropW = (frameW / dispScale).roundToInt().coerceIn(1, imageW)
        val cropH = (frameH / dispScale).roundToInt().coerceIn(1, imageH)
        // Frame center in bitmap coords: image center minus offset.
        val centerX = imageW / 2f - offsetX / dispScale
        val centerY = imageH / 2f - offsetY / dispScale
        val left = (centerX - cropW / 2f).roundToInt().coerceIn(0, max(0, imageW - cropW))
        val top = (centerY - cropH / 2f).roundToInt().coerceIn(0, max(0, imageH - cropH))
        return CropRectPx(
            left = left, top = top,
            width = min(cropW, imageW - left),
            height = min(cropH, imageH - top)
        )
    }
}
