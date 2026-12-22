package com.yunsvoid.schedulewidget.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

/**
 * Widget appearance settings, persisted in SharedPreferences.
 *
 * @param hasCustomBackground whether the user picked a background image
 * @param overlayAlpha mask concentration over the image, 0f..0.8f,
 *   baked into the bitmap handed to Glance so text stays readable
 * @param lightText true = white text (for dark images),
 *   false = dark text (for light images)
 */
data class WidgetSettingsData(
    val hasCustomBackground: Boolean = false,
    val overlayAlpha: Float = 0.35f,
    val lightText: Boolean = false
)

object WidgetSettings {

    private const val PREFS = "widget_settings"
    private const val KEY_HAS_BG = "has_custom_background"
    private const val KEY_OVERLAY = "overlay_alpha"
    private const val KEY_LIGHT_TEXT = "light_text"
    private const val BG_FILE_NAME = "widget_background.jpg"

    fun load(context: Context): WidgetSettingsData {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return WidgetSettingsData(
            hasCustomBackground = prefs.getBoolean(KEY_HAS_BG, false) &&
                backgroundFile(context).exists(),
            overlayAlpha = prefs.getFloat(KEY_OVERLAY, 0.35f).coerceIn(0f, 0.8f),
            lightText = prefs.getBoolean(KEY_LIGHT_TEXT, false)
        )
    }

    fun save(context: Context, settings: WidgetSettingsData) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_HAS_BG, settings.hasCustomBackground)
            .putFloat(KEY_OVERLAY, settings.overlayAlpha.coerceIn(0f, 0.8f))
            .putBoolean(KEY_LIGHT_TEXT, settings.lightText)
            .apply()
    }

    fun backgroundFile(context: Context): File =
        File(context.filesDir, BG_FILE_NAME)

    fun clearBackground(context: Context) {
        backgroundFile(context).delete()
        save(context, load(context).copy(hasCustomBackground = false))
    }
}

/**
 * Copies a picked image into internal storage, downscaled and
 * JPEG-compressed, and prepares the bitmap handed to Glance.
 *
 * Glance/RemoteViews cannot clip a bitmap to rounded corners reliably,
 * so the bitmap itself is pre-rounded (transparent corners) and the
 * readability mask is baked in before it is passed to ImageProvider.
 * The widget bitmap is also capped in size: RemoteViews payloads have
 * a hard transaction limit, so a full-resolution photo would fail.
 */
object WidgetBackgroundImage {

    private const val MAX_STORED_WIDTH = 900
    private const val MAX_WIDGET_WIDTH = 680
    private const val JPEG_QUALITY = 82

    /** Returns true on success. Call from a background dispatcher. */
    fun saveFromUri(context: Context, uri: Uri): Boolean {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            } ?: return false
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false

            var sample = 1
            while (bounds.outWidth / (sample * 2) >= MAX_STORED_WIDTH) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, options)
            } ?: return false

            val scaled = if (decoded.width > MAX_STORED_WIDTH) {
                val ratio = MAX_STORED_WIDTH.toFloat() / decoded.width
                Bitmap.createScaledBitmap(
                    decoded,
                    MAX_STORED_WIDTH,
                    max(1, (decoded.height * ratio).toInt()),
                    true
                )
            } else {
                decoded
            }

            FileOutputStream(WidgetSettings.backgroundFile(context)).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Loads the stored image as a widget-ready bitmap: downscaled,
     * center-cropped to a widget-friendly aspect, corners rounded,
     * mask baked in. Null when there is no custom background.
     */
    fun loadForWidget(context: Context, settings: WidgetSettingsData): Bitmap? {
        if (!settings.hasCustomBackground) return null
        val file = WidgetSettings.backgroundFile(context)
        if (!file.exists()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= MAX_WIDGET_WIDTH) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = BitmapFactory.decodeFile(file.absolutePath, options) ?: return null

            // Center-crop to at most 3:2 so tall source photos do not
            // produce an oversized bitmap; Glance crops further with
            // ContentScale.Crop depending on the widget's actual size.
            val targetRatio = 1.5f
            val cropped = if (decoded.width.toFloat() / decoded.height < targetRatio) {
                val cropHeight = (decoded.width / targetRatio).toInt().coerceAtLeast(1)
                val top = (decoded.height - cropHeight) / 2
                Bitmap.createBitmap(decoded, 0, top, decoded.width, cropHeight)
            } else {
                decoded
            }

            val result = Bitmap.createBitmap(
                cropped.width, cropped.height, Bitmap.Config.ARGB_8888
            )
            val canvas = Canvas(result)
            val radius = cropped.width * 0.07f
            val clip = Path().apply {
                addRoundRect(
                    RectF(0f, 0f, cropped.width.toFloat(), cropped.height.toFloat()),
                    radius, radius, Path.Direction.CW
                )
            }
            canvas.clipPath(clip)
            canvas.drawBitmap(
                cropped,
                Rect(0, 0, cropped.width, cropped.height),
                RectF(0f, 0f, cropped.width.toFloat(), cropped.height.toFloat()),
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            )
            // Bake the readability mask: dark mask for light text,
            // light mask for dark text.
            val maskColor = if (settings.lightText) {
                android.graphics.Color.argb(
                    (settings.overlayAlpha * 255).toInt(), 20, 10, 30
                )
            } else {
                android.graphics.Color.argb(
                    (settings.overlayAlpha * 255).toInt(), 255, 245, 250
                )
            }
            canvas.drawColor(maskColor)

            if (cropped !== decoded) cropped.recycle()
            decoded.recycle()
            result
        } catch (e: Exception) {
            null
        }
    }
}
