package com.yunsvoid.schedulewidget.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.updateAll
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.yunsvoid.schedulewidget.MainActivity
import com.yunsvoid.schedulewidget.data.CountdownColor
import com.yunsvoid.schedulewidget.data.EventColor
import com.yunsvoid.schedulewidget.data.RowStyle
import com.yunsvoid.schedulewidget.data.ScheduleDatabase
import com.yunsvoid.schedulewidget.data.TextColorMode
import com.yunsvoid.schedulewidget.data.WidgetBackgroundImage
import com.yunsvoid.schedulewidget.data.WidgetSettings
import com.yunsvoid.schedulewidget.data.WidgetSettingsData
import com.yunsvoid.schedulewidget.domain.CountdownItem
import com.yunsvoid.schedulewidget.domain.countdownLabel
import com.yunsvoid.schedulewidget.domain.dateLabel
import com.yunsvoid.schedulewidget.domain.maxWidgetRows
import com.yunsvoid.schedulewidget.domain.upcomingCountdowns
import com.yunsvoid.schedulewidget.domain.weekdayLabel
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ScheduleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ScheduleWidget()
}

/**
 * Keeps the countdown honest across midnight.
 *
 * updatePeriodMillis (30 min) is only a backstop: the system may
 * defer it (HyperOS especially), and its phase is anchored to when
 * the widget was placed, so the widget could show yesterday's
 * numbers well into the new day. An inexact allow-while-idle alarm
 * just after local midnight refreshes it promptly and re-arms
 * itself; no exact-alarm permission needed.
 */
object WidgetRefreshScheduler {
    const val ACTION_MIDNIGHT_REFRESH =
        "com.yunsvoid.schedulewidget.MIDNIGHT_REFRESH"

    fun scheduleNextMidnight(context: Context) {
        try {
            val zone = ZoneId.systemDefault()
            val nextMidnight = LocalDate.now(zone).plusDays(1)
                .atTime(0, 0, 30)
            val triggerAt = nextMidnight.atZone(zone).toInstant()
                .toEpochMilli()
            val intent = Intent(context, MidnightRefreshReceiver::class.java)
                .setAction(ACTION_MIDNIGHT_REFRESH)
            val pending = PendingIntent.getBroadcast(
                context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
            )
            val alarms = context.getSystemService(AlarmManager::class.java)
            alarms?.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP, triggerAt, pending
            )
        } catch (e: Exception) {
            // Periodic update still covers us; never crash for this.
        }
    }
}

/** Fired by the midnight alarm, boot, and clock/timezone changes. */
class MidnightRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        WidgetRefreshScheduler.scheduleNextMidnight(context)
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                ScheduleWidget().updateAll(context)
            } catch (e: Exception) {
                // No widget placed, or launcher hiccup: the periodic
                // update and next alarm still apply.
            } finally {
                pending.finish()
            }
        }
    }
}

/**
 * Home-screen countdown widget. Only user-added items, pinned first,
 * then nearest first. Fully customizable via WidgetSettingsData and
 * adaptive from a tiny 2x1 strip up to a large card.
 */
class ScheduleWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        WidgetRefreshScheduler.scheduleNextMidnight(context)
        val today = LocalDate.now()
        val items = try {
            val events = ScheduleDatabase.getInstance(context).scheduleDao().getAll()
            upcomingCountdowns(events, today)
        } catch (e: Exception) {
            emptyList()
        }
        val settings = WidgetSettings.load(context)
        val backgroundBitmap = try {
            WidgetBackgroundImage.loadForWidget(context, settings)
                ?: WidgetBackgroundImage.loadDefaultForWidget(context, settings)
        } catch (e: Exception) {
            null
        }
        provideContent {
            WidgetContent(items, today, settings, backgroundBitmap)
        }
    }
}

private fun glanceEventColor(key: String): Color = when (key) {
    EventColor.PINK -> Color(0xFFFF9EBB)
    EventColor.GREEN -> Color(0xFF5EE8A8)
    EventColor.ORANGE -> Color(0xFFFFBE7A)
    EventColor.PURPLE -> Color(0xFFC9A8FF)
    else -> Color(0xFF7AC2FF)
}

private class WidgetPalette(
    private val settings: WidgetSettingsData,
    hasBitmap: Boolean
) {
    private val preset = settings.preset
    // Dark-glass widget over a darkened background: white text unless
    // the user explicitly picked dark text.
    private val lightText = settings.textColorMode != TextColorMode.DARK
    val primary = ColorProvider(
        if (lightText) Color.White else Color(0xFF4A343C)
    )
    val secondary = ColorProvider(
        if (lightText) Color(0xFFE8CBD6) else Color(0xFF8A6B74)
    )
    val accentColor: Color = when (settings.countdownColor) {
        CountdownColor.PINK -> Color(0xFFF0567E)
        CountdownColor.PURPLE -> Color(0xFF8B5CF6)
        CountdownColor.BLUE -> Color(0xFF2E8FE8)
        CountdownColor.ORANGE -> Color(0xFFF07830)
        else -> if (lightText) preset.brightAccent else preset.accent
    }
    val accent = ColorProvider(accentColor)
    /** Theme accent drives plus button + birthday capsule. */
    val themeAccent: Color =
        if (lightText) preset.brightAccent else preset.accent
    val birthdayBg: Color = themeAccent.copy(alpha = if (lightText) 0.35f else 0.25f)
    val capsuleBg: Color =
        if (lightText) Color(0x29FFFFFF) else Color(0xB3FFFFFF)
    val background: Color = if (lightText) {
        Color(0xFF2E1B26).copy(alpha = settings.widgetOpacity)
    } else {
        preset.background.copy(alpha = settings.widgetOpacity)
    }
}

@Composable
private fun WidgetContent(
    items: List<CountdownItem>,
    today: LocalDate,
    settings: WidgetSettingsData,
    backgroundBitmap: Bitmap?
) {
    val context = LocalContext.current
    val palette = WidgetPalette(settings, backgroundBitmap != null)
    val radius = settings.cornerRadiusDp.dp
    val scale = settings.fontScale
    val size = LocalSize.current
    val compact = size.height < 95.dp          // ~1 cell tall strip
    val narrow = size.width < 190.dp           // ~2 cells wide
    val showHeader = settings.showHeader && !compact

    val openAppIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    val openAddIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(MainActivity.EXTRA_OPEN_ADD, true)
    }

    val rowGap = if (settings.compactRows) 4.dp else 8.dp
    // Fit rows to the real height (header, font scale, capsule
    // padding, date line) so the last row is never half-clipped.
    // Birthday rows are always capsules, so assume capsule height
    // whenever any visible item is a birthday.
    val maxRows = maxWidgetRows(
        heightDp = size.height.value,
        showHeader = showHeader,
        showDecor = settings.showDecor,
        showDate = settings.showDate && !narrow,
        capsuleRows = settings.rowStyle == RowStyle.CAPSULE ||
            items.any { it.event.isBirthday },
        compactRows = settings.compactRows,
        fontScale = scale
    )

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(radius)
            .clickable(actionStartActivity(openAppIntent))
    ) {
        if (backgroundBitmap != null) {
            Image(
                provider = ImageProvider(backgroundBitmap),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier.fillMaxSize().cornerRadius(radius)
            )
        } else {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(palette.background)
                    .cornerRadius(radius),
                contentAlignment = Alignment.BottomEnd
            ) {
                if (settings.showDecor && !compact) {
                    Text(
                        text = "🌸✨♪",
                        style = TextStyle(fontSize = (15 * scale).sp),
                        modifier = GlanceModifier.padding(end = 14.dp, bottom = 10.dp)
                    )
                }
            }
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(
                    horizontal = if (compact || narrow) 12.dp else 18.dp,
                    vertical = if (compact) 8.dp else 16.dp
                ),
            horizontalAlignment = if (settings.alignCenter) {
                Alignment.Horizontal.CenterHorizontally
            } else {
                Alignment.Horizontal.Start
            },
            verticalAlignment = if (compact) {
                Alignment.Vertical.CenterVertically
            } else {
                Alignment.Vertical.Top
            }
        ) {
            if (showHeader) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    Text(
                        text = "${today.monthValue}月${today.dayOfMonth}日",
                        style = TextStyle(
                            color = palette.primary,
                            fontSize = ((if (narrow) 22 else 28) * scale).sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    if (!narrow) {
                        Spacer(GlanceModifier.width(8.dp))
                        Text(
                            text = weekdayLabel(today),
                            style = TextStyle(
                                color = palette.secondary,
                                fontSize = (14 * scale).sp
                            )
                        )
                    }
                    Spacer(GlanceModifier.defaultWeight())
                    if (settings.showPlus) {
                        Box(
                            modifier = GlanceModifier
                                .size(36.dp)
                                .background(palette.themeAccent)
                                .cornerRadius(18.dp)
                                .clickable(actionStartActivity(openAddIntent)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "+",
                                style = TextStyle(
                                    color = ColorProvider(Color.White),
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
                if (settings.showDecor) {
                    Spacer(GlanceModifier.height(2.dp))
                    Text(
                        text = "🌸 我的倒计时 ♪",
                        style = TextStyle(
                            color = palette.secondary,
                            fontSize = (13 * scale).sp,
                            textAlign = if (settings.alignCenter) {
                                TextAlign.Center
                            } else {
                                TextAlign.Start
                            }
                        )
                    )
                }
                Spacer(GlanceModifier.height(if (settings.compactRows) 6.dp else 10.dp))
            }

            if (items.isEmpty()) {
                Text(
                    text = if (showHeader && settings.showPlus) {
                        "暂无事项，点＋添加 🌸"
                    } else {
                        "暂无事项 🌸"
                    },
                    style = TextStyle(
                        color = palette.secondary,
                        fontSize = (15 * scale).sp
                    ),
                    maxLines = 1
                )
            } else {
                items.take(maxRows).forEachIndexed { index, item ->
                    if (index > 0) Spacer(GlanceModifier.height(rowGap))
                    CountdownRow(
                        item = item,
                        today = today,
                        settings = settings,
                        palette = palette,
                        compact = compact,
                        narrow = narrow
                    )
                }
            }
        }
    }
}

@Composable
private fun CountdownRow(
    item: CountdownItem,
    today: LocalDate,
    settings: WidgetSettingsData,
    palette: WidgetPalette,
    compact: Boolean,
    narrow: Boolean
) {
    val event = item.event
    val scale = settings.fontScale
    val titleSize = ((if (compact) 15 else 16) * scale).sp
    val label = when {
        item.isToday && event.isBirthday && !compact -> "全天"
        else -> countdownLabel(item.daysUntil, settings.countdownStyle)
    }
    val baseTitle = event.title.trim().ifEmpty {
            if (event.isBirthday) "生日" else "事项"
        }
        val title = if (item.isToday && event.isBirthday) {
            "今天是$baseTitle"
        } else baseTitle
    val capsule = settings.rowStyle == RowStyle.CAPSULE || event.isBirthday

    val rowContext = LocalContext.current
    val editIntent = Intent(rowContext, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(MainActivity.EXTRA_EDIT_EVENT_ID, event.id)
    }
    var rowModifier = GlanceModifier.fillMaxWidth()
        .clickable(actionStartActivity(editIntent))
    if (capsule) {
        rowModifier = rowModifier
            .background(if (event.isBirthday) palette.birthdayBg else palette.capsuleBg)
            .cornerRadius(16.dp)
            .padding(
                horizontal = 12.dp,
                vertical = if (settings.compactRows || compact) 6.dp else 10.dp
            )
    }

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        val icon = event.displayIcon
        if (icon.isNotEmpty()) {
            Text(text = icon, style = TextStyle(fontSize = ((if (compact) 17 else 20) * scale).sp))
            Spacer(GlanceModifier.width(8.dp))
        } else if (!compact) {
            Box(
                modifier = GlanceModifier
                    .width(4.dp)
                    .height(34.dp)
                    .background(glanceEventColor(event.color))
                    .cornerRadius(2.dp)
            ) {}
            Spacer(GlanceModifier.width(10.dp))
        }
        if (event.pinned && !compact) {
            Text(text = "📌", style = TextStyle(fontSize = (12 * scale).sp))
            Spacer(GlanceModifier.width(4.dp))
        }
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = title,
                style = TextStyle(
                    color = palette.primary,
                    fontSize = titleSize,
                    fontWeight = FontWeight.Medium,
                    textAlign = if (settings.alignCenter) TextAlign.Center else TextAlign.Start
                ),
                maxLines = 1
            )
            if (!compact && !narrow && settings.showDate) {
                Text(
                    text = dateLabel(item.occurrenceDate, today) +
                        if (event.isBirthday) " · 全天" else "",
                    style = TextStyle(
                        color = palette.secondary,
                        fontSize = (12 * scale).sp,
                        textAlign = if (settings.alignCenter) {
                            TextAlign.Center
                        } else {
                            TextAlign.Start
                        }
                    ),
                    maxLines = 1
                )
            }
        }
        Spacer(GlanceModifier.width(8.dp))
        Text(
            text = label,
            style = TextStyle(
                color = if (settings.countdownColor == CountdownColor.THEME &&
                    !event.isBirthday
                ) {
                    ColorProvider(glanceEventColor(event.color))
                } else {
                    palette.accent
                },
                fontSize = ((if (compact) 15 else 16) * scale).sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
    }
}
