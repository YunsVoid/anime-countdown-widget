package com.yunsvoid.schedulewidget.domain

import com.yunsvoid.schedulewidget.data.ScheduleEvent
import java.time.LocalDate
import java.time.Year
import java.time.temporal.ChronoUnit

/**
 * Pure date / countdown logic. No Android dependencies so it can be
 * unit-tested on the JVM.
 *
 * Product rule: the widget is a countdown list of items the user added
 * on purpose. Everything upcoming is shown nearest-first; expired
 * one-off items drop out of the widget.
 */

/** An event resolved to its next occurrence on or after "today". */
data class CountdownItem(
    val event: ScheduleEvent,
    val occurrenceDate: LocalDate,
    /** 0 = today, 1 = tomorrow, ... */
    val daysUntil: Long
) {
    val isToday: Boolean get() = daysUntil == 0L
}

/**
 * The date this event falls on in [year].
 * Feb 29 yearly events fall on Feb 28 in non-leap years.
 */
fun occurrenceInYear(event: ScheduleEvent, year: Int): LocalDate {
    val base = event.date
    val day = if (base.monthValue == 2 && base.dayOfMonth == 29 && !Year.isLeap(year.toLong())) {
        28
    } else {
        base.dayOfMonth
    }
    return LocalDate.of(year, base.monthValue, day)
}

/**
 * Next occurrence on or after [from], or null when a one-off event is
 * already in the past. Yearly events roll forward forever.
 */
fun nextOccurrence(event: ScheduleEvent, from: LocalDate): LocalDate? {
    if (!event.repeatYearly) {
        return if (event.date.isBefore(from)) null else event.date
    }
    val thisYear = occurrenceInYear(event, from.year)
    return if (thisYear.isBefore(from)) occurrenceInYear(event, from.year + 1) else thisYear
}

/** True when [event] occurs on [date] (yearly repeats included). */
fun occursOn(event: ScheduleEvent, date: LocalDate): Boolean {
    if (!event.repeatYearly) return event.date == date
    return occurrenceInYear(event, date.year) == date
}

/** Whole days from [from] to [target]; negative when [target] is past. */
fun daysBetween(from: LocalDate, target: LocalDate): Long =
    ChronoUnit.DAYS.between(from, target)

/**
 * Countdown list for the widget and the in-app list: every upcoming
 * user-added item, nearest first. No time window limit — the widget
 * simply shows as many as fit. Same-day ties put birthdays first,
 * then earlier-created items first.
 */
fun upcomingCountdowns(events: List<ScheduleEvent>, today: LocalDate): List<CountdownItem> =
    events.mapNotNull { event ->
        val next = nextOccurrence(event, today) ?: return@mapNotNull null
        CountdownItem(event, next, daysBetween(today, next))
    }.sortedWith(
        // Pinned first (even if farther away), then nearest first.
        compareByDescending<CountdownItem> { it.event.pinned }
            .thenBy { it.daysUntil }
            .thenByDescending { it.event.isBirthday }
            .thenBy { it.event.createdAt }
    )

/** One-off items whose date has passed, most recently expired first. */
fun expiredEvents(events: List<ScheduleEvent>, today: LocalDate): List<ScheduleEvent> =
    events.filter { !it.repeatYearly && it.date.isBefore(today) }
        .sortedByDescending { it.dateEpochDay }

object CountdownStyle {
    const val REMAIN = "REMAIN"   // 还有19天
    const val AFTER = "AFTER"     // 19天后
    const val DDAY = "DDAY"       // D-19
}

/** Right-hand countdown label in the chosen style. */
fun countdownLabel(daysUntil: Long, style: String = CountdownStyle.REMAIN): String = when {
    daysUntil <= 0L -> if (style == CountdownStyle.DDAY) "D-Day" else "就是今天"
    style == CountdownStyle.AFTER -> "${daysUntil}天后"
    style == CountdownStyle.DDAY -> "D-${daysUntil}"
    else -> "还有${daysUntil}天"
}

/**
 * Title shown on the day itself. Birthdays read naturally:
 * 朋友生日 -> 今天是朋友生日. Other items keep their own title.
 */
fun todayTitle(event: ScheduleEvent): String =
    if (event.isBirthday) "今天是${event.title}" else event.title

/** Short date label, e.g. 1月11日. Includes the year when it differs. */
fun dateLabel(date: LocalDate, today: LocalDate): String =
    if (date.year == today.year) {
        "${date.monthValue}月${date.dayOfMonth}日"
    } else {
        "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
    }

private val WEEKDAYS = listOf("星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日")

fun weekdayLabel(date: LocalDate): String = WEEKDAYS[date.dayOfWeek.value - 1]

/**
 * Import guard: an epoch-day outside this range (e.g. from a corrupt
 * or hand-edited backup file) would make [ScheduleEvent.date] throw
 * on every launch, bricking the app until data is cleared.
 */
fun isSaneEpochDay(epochDay: Long): Boolean =
    epochDay in LocalDate.of(1900, 1, 1).toEpochDay()..
        LocalDate.of(2200, 12, 31).toEpochDay()

/**
 * How many countdown rows fit in a widget of [heightDp] without the
 * last row being clipped. Accounts for the header block, font scale,
 * capsule padding and the date sub-line, and stays conservative:
 * showing one row fewer beats a half-cut row.
 */
fun maxWidgetRows(
    heightDp: Float,
    showHeader: Boolean,
    showDecor: Boolean,
    showDate: Boolean,
    capsuleRows: Boolean,
    compactRows: Boolean,
    fontScale: Float
): Int {
    if (heightDp < 95f) return 1 // one-cell strip
    var available = heightDp - 28f // vertical padding (bottom may give 4)
    if (showHeader) {
        available -= 36f * fontScale // date title line
        if (showDecor) available -= 18f * fontScale
        available -= if (compactRows) 6f else 10f
    }
    val textHeight = (if (showDate) 36f else 22f) * fontScale
    val rowHeight = textHeight +
        (if (capsuleRows) (if (compactRows) 12f else 20f) else 0f)
    val gap = if (compactRows) 4f else 8f
    var rows = 0
    var used = 0f
    while (rows < 8) {
        val need = rowHeight + if (rows == 0) 0f else gap
        if (used + need > available) break
        used += need
        rows++
    }
    return maxOf(1, rows)
}
