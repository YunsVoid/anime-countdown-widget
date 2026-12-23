package com.yunsvoid.schedulewidget.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.Matrix
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.ui.graphics.Color
import com.yunsvoid.schedulewidget.R
import com.yunsvoid.schedulewidget.domain.CountdownStyle
import android.util.Log
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

/** Theme presets (used when no custom background image, and app UI). */
data class ThemePreset(
    val key: String,
    val label: String,
    val background: Color,
    val backgroundAlt: Color,
    val accent: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val isDark: Boolean = false
) {
    /** Bright variant that stays legible on the dark-glass widget. */
    val brightAccent: Color get() = when (key) {
        ThemePresets.GRAPE -> Color(0xFFC9A8FF)
        ThemePresets.SKY -> Color(0xFF7AC2FF)
        ThemePresets.MINT -> Color(0xFF5EE8A8)
        ThemePresets.PEACH -> Color(0xFFFFBE7A)
        ThemePresets.NIGHT -> Color(0xFFFFB9D2)
        else -> Color(0xFFFF9EBB)
    }
}

object ThemePresets {
    const val SAKURA = "SAKURA"
    const val GRAPE = "GRAPE"
    const val SKY = "SKY"
    const val MINT = "MINT"
    const val PEACH = "PEACH"
    const val NIGHT = "NIGHT"

    val ALL = listOf(
        // Default palette sampled from the bundled background artwork:
        // soft pink hair, pale blue-grey tie, dark grey skirt.
        ThemePreset(SAKURA, "粉发少女", Color(0xFFF7E8EC), Color(0xFFEFD3DB),
            Color(0xFFD97B93), Color(0xFF4A343C), Color(0xFF8A6B74)),
        ThemePreset(GRAPE, "葡萄紫", Color(0xFFF0E8FF), Color(0xFFDFCFFF),
            Color(0xFF8B5CF6), Color(0xFF38244D), Color(0xFF7E6BA3)),
        ThemePreset(SKY, "天空蓝", Color(0xFFE3F2FF), Color(0xFFC9E6FF),
            Color(0xFF2E8FE8), Color(0xFF1D3550), Color(0xFF5F7E9E)),
        ThemePreset(MINT, "薄荷绿", Color(0xFFE2F7EE), Color(0xFFC8F0DC),
            Color(0xFF1FA97A), Color(0xFF1E4034), Color(0xFF5C8574)),
        ThemePreset(PEACH, "蜜桃橙", Color(0xFFFFEFE3), Color(0xFFFFDFC4),
            Color(0xFFF07830), Color(0xFF4D2E1A), Color(0xFFA37A5C)),
        ThemePreset(NIGHT, "夜空", Color(0xFF232040), Color(0xFF171430),
            Color(0xFFFFB9D2), Color(0xFFFFFFFF), Color(0xFFC9C2E8), isDark = true)
    )

    fun byKey(key: String): ThemePreset = ALL.firstOrNull { it.key == key } ?: ALL.first()
}

object TextColorMode {
    const val DARK = "DARK"
    const val LIGHT = "LIGHT"
    const val THEME = "THEME"
}

object CountdownColor {
    const val THEME = "THEME"
    const val PINK = "PINK"
    const val PURPLE = "PURPLE"
    const val BLUE = "BLUE"
    const val ORANGE = "ORANGE"
}

object RowStyle {
    const val PLAIN = "PLAIN"
    const val CAPSULE = "CAPSULE"
}

/**
 * All widget customization, persisted in SharedPreferences.
 * Sliders are applied on release in the UI to avoid constant redraws.
 */
data class WidgetSettingsData(
    val hasCustomBackground: Boolean = false,
    /** Mask over the background image, 0f..0.8f, baked into bitmap. */
    val overlayAlpha: Float = 0.2f,
    /** Background image blur, 0f..1f, baked via downscale/upscale. */
    val blurAmount: Float = 0f,
    val themePreset: String = ThemePresets.SAKURA,
    /** Overall widget background opacity, 0.3f..1f. */
    val widgetOpacity: Float = 1f,
    val textColorMode: String = TextColorMode.THEME,
    val countdownColor: String = CountdownColor.THEME,
    /** Font size scale, 0.8f..1.3f. */
    val fontScale: Float = 1f,
    /** Corner radius in dp, 0..32. */
    val cornerRadiusDp: Int = 24,
    val showHeader: Boolean = true,
    val showPlus: Boolean = true,
    val showDecor: Boolean = false,
    val showDate: Boolean = true,
    val countdownStyle: String = CountdownStyle.REMAIN,
    val rowStyle: String = RowStyle.PLAIN,
    val compactRows: Boolean = false,
    val alignCenter: Boolean = false
) {
    val preset: ThemePreset get() = ThemePresets.byKey(themePreset)

    /** Dark-glass widget: white text unless dark text was picked. */
    val lightText: Boolean get() = textColorMode != TextColorMode.DARK
}

object WidgetSettings {

    private const val PREFS = "widget_settings"
    private const val BG_FILE_NAME = "widget_background.jpg"
    private const val BG_ORIGINAL_FILE_NAME = "widget_background_original.jpg"

    fun load(context: Context): WidgetSettingsData {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // Migrate old light_text boolean if new key absent.
        val textMode = p.getString("text_color_mode", null)
            ?: if (p.getBoolean("light_text", false)) TextColorMode.LIGHT else TextColorMode.THEME
        return WidgetSettingsData(
            hasCustomBackground = p.getBoolean("has_custom_background", false) &&
                backgroundFile(context).exists(),
            overlayAlpha = p.getFloat("overlay_alpha", 0.2f).coerceIn(0f, 0.8f),
            blurAmount = p.getFloat("blur_amount", 0f).coerceIn(0f, 1f),
            themePreset = p.getString("theme_preset", ThemePresets.SAKURA) ?: ThemePresets.SAKURA,
            widgetOpacity = p.getFloat("widget_opacity", 1f).coerceIn(0.3f, 1f),
            textColorMode = textMode,
            countdownColor = p.getString("countdown_color", CountdownColor.THEME) ?: CountdownColor.THEME,
            fontScale = p.getFloat("font_scale", 1f).coerceIn(0.8f, 1.3f),
            cornerRadiusDp = p.getInt("corner_radius_dp", 24).coerceIn(0, 32),
            showHeader = p.getBoolean("show_header", true),
            showPlus = p.getBoolean("show_plus", true),
            showDecor = p.getBoolean("show_decor", false),
            showDate = p.getBoolean("show_date", true),
            countdownStyle = p.getString("countdown_style", CountdownStyle.REMAIN) ?: CountdownStyle.REMAIN,
            rowStyle = p.getString("row_style", RowStyle.PLAIN) ?: RowStyle.PLAIN,
            compactRows = p.getBoolean("compact_rows", false),
            alignCenter = p.getBoolean("align_center", false)
        )
    }

    fun save(context: Context, s: WidgetSettingsData) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("has_custom_background", s.hasCustomBackground)
            .putFloat("overlay_alpha", s.overlayAlpha.coerceIn(0f, 0.8f))
            .putFloat("blur_amount", s.blurAmount.coerceIn(0f, 1f))
            .putString("theme_preset", s.themePreset)
            .putFloat("widget_opacity", s.widgetOpacity.coerceIn(0.3f, 1f))
            .putString("text_color_mode", s.textColorMode)
            .putString("countdown_color", s.countdownColor)
            .putFloat("font_scale", s.fontScale.coerceIn(0.8f, 1.3f))
            .putInt("corner_radius_dp", s.cornerRadiusDp.coerceIn(0, 32))
            .putBoolean("show_header", s.showHeader)
            .putBoolean("show_plus", s.showPlus)
            .putBoolean("show_decor", s.showDecor)
            .putBoolean("show_date", s.showDate)
            .putString("countdown_style", s.countdownStyle)
            .putString("row_style", s.rowStyle)
            .putBoolean("compact_rows", s.compactRows)
            .putBoolean("align_center", s.alignCenter)
            .apply()
    }

    fun backgroundFile(context: Context): File = File(context.filesDir, BG_FILE_NAME)

    /** Uncropped copy of the picked image, kept for re-cropping. */
    fun backgroundOriginalFile(context: Context): File =
        File(context.filesDir, BG_ORIGINAL_FILE_NAME)

    fun clearBackground(context: Context) {
        backgroundFile(context).delete()
        backgroundOriginalFile(context).delete()
        save(context, load(context).copy(hasCustomBackground = false))
    }
}

/**
 * Copies a picked image into internal storage and prepares the bitmap
 * handed to Glance: downscaled, center-cropped, blurred (optional),
 * corners pre-rounded, mask + opacity baked in. Glance/RemoteViews
 * cannot do these reliably and has a hard payload limit.
 */
object WidgetBackgroundImage {

    private const val TAG = "WidgetBackground"

    private const val MAX_STORED_WIDTH = 720
    // RemoteViews payloads share a ~1MB binder transaction; a 480px
    // wide ARGB bitmap (~0.6MB) stays safely under it on HyperOS etc.
    private const val MAX_WIDGET_WIDTH = 480
    private const val JPEG_QUALITY = 82

    /** Longest edge kept for the crop screen / stored original. */
    private const val MAX_ORIGINAL_EDGE = 1600

    /** Picked-file size cap; phone photos are far below this. */
    private const val MAX_PICKED_BYTES = 40 * 1024 * 1024

    /**
     * Decodes a picked image for the crop screen (EXIF rotation
     * applied, longest edge <= 1600px). Returns bitmap to error:
     * exactly one of the two is non-null. Background dispatcher only.
     *
     * The picker URI is read exactly ONCE into bytes: some OEM photo
     * pickers (HyperOS) hand out streams that cannot be reopened, so
     * bounds/EXIF/decode must each read from the byte array instead
     * of opening the URI three times (that made every pick fail).
     */
    fun decodePicked(context: Context, uri: Uri): Pair<Bitmap?, String?> {
        val bytes = try {
            // Read with a cap: a giant file must not OOM the app.
            context.contentResolver.openInputStream(uri)?.use { input ->
                val buffer = java.io.ByteArrayOutputStream()
                val chunk = ByteArray(64 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(chunk)
                    if (read < 0) break
                    total += read
                    if (total > MAX_PICKED_BYTES) {
                        return null to "这张图太大了，换一张小一点的试试"
                    }
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            }
        } catch (e: Exception) {
            Log.e(TAG, "open picked image failed", e)
            null
        } ?: return null to "这张图打不开，换一张试试"
        if (bytes.isEmpty()) return null to "这张图是空的，换一张试试"

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            Log.e(TAG, "decode bounds failed, mime=" + bounds.outMimeType)
            return null to "这张图格式不支持，换 JPG/PNG 试试"
        }
        val orientation = try {
            ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } catch (e: Exception) {
            Log.w(TAG, "EXIF read failed, assuming normal", e)
            ExifInterface.ORIENTATION_NORMAL
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = calculateSampleSize(
                max(bounds.outWidth, bounds.outHeight), MAX_ORIGINAL_EDGE
            )
        }
        val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            ?: return null to "这张图格式不支持，换 JPG/PNG 试试"
        val oriented = applyExifOrientation(raw, orientation)
        if (oriented !== raw) raw.recycle()
        val longest = max(oriented.width, oriented.height)
        if (longest <= MAX_ORIGINAL_EDGE) return oriented to null
        val ratio = MAX_ORIGINAL_EDGE.toFloat() / longest
        val scaled = Bitmap.createScaledBitmap(
            oriented,
            max(1, (oriented.width * ratio).toInt()),
            max(1, (oriented.height * ratio).toInt()), true
        )
        oriented.recycle()
        return scaled to null
    }

    /** Loads the stored original (or current background) for re-crop. */
    fun loadOriginal(context: Context): Bitmap? {
        val original = WidgetSettings.backgroundOriginalFile(context)
        val file = if (original.exists()) original
            else WidgetSettings.backgroundFile(context)
        if (!file.exists()) return null
        return try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (e: Exception) {
            Log.e(TAG, "load original failed", e)
            null
        }
    }

    /**
     * Saves the user's chosen crop as the widget background and keeps
     * the uncropped original for later re-cropping.
     * Returns null on success, or a user-facing failure reason.
     */
    fun saveCropped(
        context: Context, original: Bitmap,
        left: Int, top: Int, width: Int, height: Int
    ): String? {
        val safeLeft = left.coerceIn(0, max(0, original.width - 1))
        val safeTop = top.coerceIn(0, max(0, original.height - 1))
        val safeW = width.coerceIn(1, original.width - safeLeft)
        val safeH = height.coerceIn(1, original.height - safeTop)
        val croppedRaw = Bitmap.createBitmap(original, safeLeft, safeTop, safeW, safeH)
        val cropped = if (croppedRaw.width > MAX_STORED_WIDTH) {
            val ratio = MAX_STORED_WIDTH.toFloat() / croppedRaw.width
            Bitmap.createScaledBitmap(
                croppedRaw, MAX_STORED_WIDTH,
                max(1, (croppedRaw.height * ratio).toInt()), true
            )
        } else croppedRaw
        return try {
            FileOutputStream(WidgetSettings.backgroundOriginalFile(context)).use { out ->
                original.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            FileOutputStream(WidgetSettings.backgroundFile(context)).use { out ->
                if (!cropped.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) {
                    return "背景图保存失败，再试一次"
                }
            }
            null
        } catch (e: Exception) {
            Log.e(TAG, "write background file failed", e)
            "背景图保存失败，再试一次"
        } finally {
            if (cropped !== croppedRaw) cropped.recycle()
            croppedRaw.recycle()
        }
    }

    /** Power-of-two sample size bringing [width] to about [maxWidth]. */
    internal fun calculateSampleSize(width: Int, maxWidth: Int): Int {
        var sample = 1
        while (width / (sample * 2) >= maxWidth) sample *= 2
        return sample
    }

    /** Cheap blur: shrink hard, then scale back up with filtering. */
    private fun blurred(source: Bitmap, amount: Float): Bitmap {
        if (amount <= 0.01f) return source
        val factor = 1f + amount * 14f
        val smallW = max(8, (source.width / factor).toInt())
        val smallH = max(8, (source.height / factor).toInt())
        val small = Bitmap.createScaledBitmap(source, smallW, smallH, true)
        val back = Bitmap.createScaledBitmap(small, source.width, source.height, true)
        small.recycle()
        return back
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f); matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f); matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return try {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (e: Exception) {
            bitmap
        }
    }

    /**
     * Default widget background: the bundled artwork, cropped toward the
     * face (top-biased), downscaled to <=480px wide and masked lightly
     * so dark text stays readable. Used until the user picks their own.
     */
    fun loadDefaultForWidget(context: Context, settings: WidgetSettingsData): Bitmap? {
        return try {
            val options = BitmapFactory.Options().apply { inSampleSize = 2 }
            val decoded = BitmapFactory.decodeResource(
                context.resources, R.drawable.app_background, options
            ) ?: return null
            val downscaled = if (decoded.width > MAX_WIDGET_WIDTH) {
                val ratio = MAX_WIDGET_WIDTH.toFloat() / decoded.width
                Bitmap.createScaledBitmap(
                    decoded, MAX_WIDGET_WIDTH,
                    max(1, (decoded.height * ratio).toInt()), true
                )
            } else decoded
            val cropHeight = (downscaled.width / 1.5f).toInt().coerceAtLeast(1)
            val top = (downscaled.height * 0.06f).toInt()
                .coerceAtMost(max(0, downscaled.height - cropHeight))
            val croppedRaw = Bitmap.createBitmap(
                downscaled, 0, top, downscaled.width,
                cropHeight.coerceAtMost(downscaled.height - top)
            )
            val cropped = blurred(croppedRaw, settings.blurAmount)
            val result = Bitmap.createBitmap(
                cropped.width, cropped.height, Bitmap.Config.ARGB_8888
            )
            val canvas = Canvas(result)
            val radius = settings.cornerRadiusDp * (cropped.width / 360f)
            if (radius > 0.5f) {
                val clip = Path().apply {
                    addRoundRect(
                        RectF(0f, 0f, cropped.width.toFloat(), cropped.height.toFloat()),
                        radius, radius, Path.Direction.CW
                    )
                }
                canvas.clipPath(clip)
            }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = (settings.widgetOpacity.coerceIn(0.3f, 1f) * 255).toInt()
            }
            canvas.drawBitmap(
                cropped,
                Rect(0, 0, cropped.width, cropped.height),
                RectF(0f, 0f, cropped.width.toFloat(), cropped.height.toFloat()),
                paint
            )
            // Dark plum mask (overlay slider) so white text reads;
            // white mask only when dark text was explicitly picked.
            if (settings.lightText) {
                val alpha = ((0.25f + settings.overlayAlpha * 0.65f) * 255).toInt()
                canvas.drawColor(android.graphics.Color.argb(alpha, 42, 22, 34))
            } else {
                val alpha = (settings.overlayAlpha * 255).toInt()
                canvas.drawColor(android.graphics.Color.argb(alpha, 255, 245, 250))
            }
            if (cropped !== croppedRaw) cropped.recycle()
            if (croppedRaw !== downscaled) croppedRaw.recycle()
            if (downscaled !== decoded) downscaled.recycle()
            decoded.recycle()
            result
        } catch (e: Exception) {
            null
        }
    }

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

            // The stored file is already the exact region the user
            // picked on the crop screen: never re-crop it here.
            // Just fit it inside 480x360 so the ARGB payload stays
            // safely under the RemoteViews binder limit.
            val fitRatio = minOf(
                1f,
                MAX_WIDGET_WIDTH.toFloat() / decoded.width,
                360f / decoded.height
            )
            val cropped = if (fitRatio < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    max(1, (decoded.width * fitRatio).toInt()),
                    max(1, (decoded.height * fitRatio).toInt()), true
                )
            } else decoded

            val softened = blurred(cropped, settings.blurAmount)

            val result = Bitmap.createBitmap(
                softened.width, softened.height, Bitmap.Config.ARGB_8888
            )
            val canvas = Canvas(result)
            // Approximate dp radius on a ~360dp-wide widget bitmap.
            val radius = settings.cornerRadiusDp * (softened.width / 360f)
            if (radius > 0.5f) {
                val clip = Path().apply {
                    addRoundRect(
                        RectF(0f, 0f, softened.width.toFloat(), softened.height.toFloat()),
                        radius, radius, Path.Direction.CW
                    )
                }
                canvas.clipPath(clip)
            }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = (settings.widgetOpacity.coerceIn(0.3f, 1f) * 255).toInt()
            }
            canvas.drawBitmap(
                softened,
                Rect(0, 0, softened.width, softened.height),
                RectF(0f, 0f, softened.width.toFloat(), softened.height.toFloat()),
                paint
            )
            val maskColor = if (settings.lightText) {
                android.graphics.Color.argb(
                    ((0.25f + settings.overlayAlpha * 0.65f) * 255).toInt(),
                    42, 22, 34
                )
            } else {
                android.graphics.Color.argb(
                    (settings.overlayAlpha * 255).toInt(), 255, 245, 250
                )
            }
            canvas.drawColor(maskColor)

            if (softened !== cropped) softened.recycle()
            if (cropped !== decoded) cropped.recycle()
            decoded.recycle()
            result
        } catch (e: Exception) {
            null
        }
    }
}
