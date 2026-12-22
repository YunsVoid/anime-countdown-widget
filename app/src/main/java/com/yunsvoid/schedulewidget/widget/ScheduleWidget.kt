package com.yunsvoid.schedulewidget.widget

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
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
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
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.yunsvoid.schedulewidget.MainActivity
import com.yunsvoid.schedulewidget.data.EventColor
import com.yunsvoid.schedulewidget.data.ScheduleDatabase
import com.yunsvoid.schedulewidget.data.WidgetBackgroundImage
import com.yunsvoid.schedulewidget.data.WidgetSettings
import com.yunsvoid.schedulewidget.data.WidgetSettingsData
import com.yunsvoid.schedulewidget.domain.CountdownItem
import com.yunsvoid.schedulewidget.domain.countdownLabel
import com.yunsvoid.schedulewidget.domain.dateLabel
import com.yunsvoid.schedulewidget.domain.todayTitle
import com.yunsvoid.schedulewidget.domain.upcomingCountdowns
import com.yunsvoid.schedulewidget.domain.weekdayLabel
import java.time.LocalDate

class ScheduleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ScheduleWidget()
}

/**
 * Home-screen countdown widget. Shows only items the user added on
 * purpose, nearest first, each with its countdown. Expired one-off
 * items never appear here.
 *
 * Background: by default an anime pink surface with sakura/star/note
 * decorations (Glance has no gradient fill, so the default is a solid
 * sakura pink). If the user picked a background image in the app, the
 * pre-rounded, mask-baked bitmap is drawn full-bleed behind the text.
 */
class ScheduleWidget : GlanceAppWidget() {

    // Exact size so the row count adapts when the user resizes.
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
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
        } catch (e: Exception) {
            null
        }
        provideContent {
            WidgetContent(
                items = items,
                today = today,
                settings = settings,
                backgroundBitmap = backgroundBitmap
            )
        }
    }
}

private val AccentPink = Color(0xFFFF7FA5)
private val DefaultBg = Color(0xFFFFE9F4)

private fun glanceEventColor(key: String): Color = when (key) {
    EventColor.PINK -> Color(0xFFFF7FA5)
    EventColor.GREEN -> Color(0xFF3ECF8E)
    EventColor.ORANGE -> Color(0xFFFFA94D)
    EventColor.PURPLE -> Color(0xFFB388FF)
    else -> Color(0xFF5EB1F7)
}

/** Text colors resolved from the background settings. */
private class WidgetPalette(settings: WidgetSettingsData, hasBitmap: Boolean) {
    private val lightText = hasBitmap && settings.lightText
    val primary: ColorProvider = ColorProvider(
        if (lightText) Color.White else Color(0xFF4A2B3D)
    )
    val secondary: ColorProvider = ColorProvider(
        if (lightText) Color(0xE6FFFFFF) else Color(0xFF9A6B84)
    )
    val accent: ColorProvider = ColorProvider(
        if (lightText) Color(0xFFFFB9D2) else Color(0xFFF0567E)
    )
    val birthdayBg: Color = if (lightText) Color(0x66FF7FA5) else Color(0xE6FFDCE9)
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
    val openAppIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    val openAddIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(MainActivity.EXTRA_OPEN_ADD, true)
    }

    val height = LocalSize.current.height
    val maxRows = when {
        height < 170.dp -> 2
        height < 240.dp -> 3
        height < 320.dp -> 4
        else -> 6
    }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .clickable(actionStartActivity(openAppIntent))
    ) {
        if (backgroundBitmap != null) {
            // Bitmap is pre-rounded with the mask baked in (see
            // WidgetBackgroundImage); Crop fills any widget size.
            Image(
                provider = ImageProvider(backgroundBitmap),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier.fillMaxSize().cornerRadius(24.dp)
            )
        } else {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(DefaultBg)
                    .cornerRadius(24.dp),
                contentAlignment = Alignment.BottomEnd
            ) {
                Text(
                    text = "🌸✨♪",
                    style = TextStyle(fontSize = 15.sp),
                    modifier = GlanceModifier
                        .padding(end = 14.dp, bottom = 10.dp)
                )
            }
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            // Header: big date + weekday, pink "+" quick-add on the right.
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Text(
                    text = "${today.monthValue}月${today.dayOfMonth}日",
                    style = TextStyle(
                        color = palette.primary,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(GlanceModifier.width(8.dp))
                Text(
                    text = weekdayLabel(today),
                    style = TextStyle(color = palette.secondary, fontSize = 14.sp)
                )
                Spacer(GlanceModifier.defaultWeight())
                Box(
                    modifier = GlanceModifier
                        .size(36.dp)
                        .background(AccentPink)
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
            Spacer(GlanceModifier.height(2.dp))
            Text(
                text = "🌸 我的倒计时 ♪",
                style = TextStyle(color = palette.secondary, fontSize = 13.sp)
            )
            Spacer(GlanceModifier.height(10.dp))

            if (items.isEmpty()) {
                Text(
                    text = "暂无事项，点＋添加 🌸",
                    style = TextStyle(color = palette.secondary, fontSize = 15.sp)
                )
            } else {
                items.take(maxRows).forEachIndexed { index, item ->
                    if (index > 0) Spacer(GlanceModifier.height(8.dp))
                    if (item.event.isBirthday) {
                        BirthdayRow(item = item, today = today, palette = palette)
                    } else {
                        NormalRow(item = item, today = today, palette = palette)
                    }
                }
            }
        }
    }
}

@Composable
private fun NormalRow(item: CountdownItem, today: LocalDate, palette: WidgetPalette) {
    val event = item.event
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        Box(
            modifier = GlanceModifier
                .width(4.dp)
                .height(34.dp)
                .background(glanceEventColor(event.color))
                .cornerRadius(2.dp)
        ) {}
        Spacer(GlanceModifier.width(10.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = if (item.isToday) todayTitle(event) else event.title,
                style = TextStyle(
                    color = palette.primary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
            Text(
                text = dateLabel(item.occurrenceDate, today),
                style = TextStyle(color = palette.secondary, fontSize = 12.sp),
                maxLines = 1
            )
        }
        Spacer(GlanceModifier.width(8.dp))
        Text(
            text = countdownLabel(item.daysUntil),
            style = TextStyle(
                color = ColorProvider(glanceEventColor(event.color)),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        )
    }
}

@Composable
private fun BirthdayRow(item: CountdownItem, today: LocalDate, palette: WidgetPalette) {
    val event = item.event
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(palette.birthdayBg)
            .cornerRadius(16.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        Text(text = "🎂", style = TextStyle(fontSize = 22.sp))
        Spacer(GlanceModifier.width(10.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = if (item.isToday) todayTitle(event) else event.title,
                style = TextStyle(
                    color = palette.primary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
            Text(
                text = "${dateLabel(item.occurrenceDate, today)} · 全天",
                style = TextStyle(color = palette.secondary, fontSize = 12.sp),
                maxLines = 1
            )
        }
        Spacer(GlanceModifier.width(8.dp))
        Text(
            text = if (item.isToday) "全天" else countdownLabel(item.daysUntil),
            style = TextStyle(
                color = palette.accent,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        )
    }
}
