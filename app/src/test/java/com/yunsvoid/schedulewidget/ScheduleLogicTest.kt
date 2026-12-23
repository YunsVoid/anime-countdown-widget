package com.yunsvoid.schedulewidget

import com.yunsvoid.schedulewidget.data.EventColor
import com.yunsvoid.schedulewidget.data.EventType
import com.yunsvoid.schedulewidget.data.ScheduleEvent
import com.yunsvoid.schedulewidget.domain.CountdownStyle
import com.yunsvoid.schedulewidget.domain.countdownLabel
import com.yunsvoid.schedulewidget.domain.daysBetween
import com.yunsvoid.schedulewidget.domain.expiredEvents
import com.yunsvoid.schedulewidget.domain.isSaneEpochDay
import com.yunsvoid.schedulewidget.domain.maxWidgetRows
import com.yunsvoid.schedulewidget.domain.nextOccurrence
import com.yunsvoid.schedulewidget.domain.occursOn
import com.yunsvoid.schedulewidget.domain.todayTitle
import com.yunsvoid.schedulewidget.domain.upcomingCountdowns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ScheduleLogicTest {

    private fun event(
        title: String,
        date: LocalDate,
        type: String = EventType.NORMAL,
        repeatYearly: Boolean = false,
        pinned: Boolean = false,
        createdAt: Long = 0L
    ) = ScheduleEvent(
        title = title,
        dateEpochDay = date.toEpochDay(),
        type = type,
        color = EventColor.BLUE,
        repeatYearly = repeatYearly,
        pinned = pinned,
        createdAt = createdAt
    )

    @Test
    fun `countdown from Dec 23 to next Jan 11 is 19 days`() {
        val today = LocalDate.of(2026, 12, 23)
        val birthday = event(
            "朋友生日", LocalDate.of(2027, 1, 11),
            type = EventType.BIRTHDAY, repeatYearly = true
        )
        assertEquals(19L, daysBetween(today, LocalDate.of(2027, 1, 11)))
        val items = upcomingCountdowns(listOf(birthday), today)
        assertEquals(1, items.size)
        assertEquals(19L, items[0].daysUntil)
        assertEquals("还有19天", countdownLabel(items[0].daysUntil))
    }

    @Test
    fun `yearly birthday rolls to next year after it passes`() {
        val birthday = event(
            "朋友生日", LocalDate.of(2026, 1, 11),
            type = EventType.BIRTHDAY, repeatYearly = true
        )
        assertEquals(
            LocalDate.of(2027, 1, 11),
            nextOccurrence(birthday, LocalDate.of(2026, 12, 23))
        )
        // On the day itself it is today, not next year.
        assertEquals(
            LocalDate.of(2027, 1, 11),
            nextOccurrence(birthday, LocalDate.of(2027, 1, 11))
        )
    }

    @Test
    fun `feb 29 yearly event falls on feb 28 in non-leap years`() {
        val leap = event(
            "闰日纪念", LocalDate.of(2024, 2, 29), repeatYearly = true
        )
        assertEquals(
            LocalDate.of(2025, 2, 28),
            nextOccurrence(leap, LocalDate.of(2025, 1, 1))
        )
        assertEquals(
            LocalDate.of(2028, 2, 29),
            nextOccurrence(leap, LocalDate.of(2027, 3, 1))
        )
        assertTrue(occursOn(leap, LocalDate.of(2025, 2, 28)))
        assertFalse(occursOn(leap, LocalDate.of(2025, 3, 1)))
    }

    @Test
    fun `expired one-off items are filtered out of countdowns`() {
        val today = LocalDate.of(2026, 12, 23)
        val past = event("已过期的事", LocalDate.of(2026, 12, 20))
        val future = event("未来的事", LocalDate.of(2026, 12, 25))
        assertNull(nextOccurrence(past, today))
        val items = upcomingCountdowns(listOf(past, future), today)
        assertEquals(listOf("未来的事"), items.map { it.event.title })
        assertEquals(listOf("已过期的事"), expiredEvents(listOf(past, future), today).map { it.title })
    }

    @Test
    fun `countdowns sort nearest first with no time window limit`() {
        val today = LocalDate.of(2026, 12, 23)
        val far = event("半年后的事", LocalDate.of(2027, 6, 1))
        val near = event("明天的事", LocalDate.of(2026, 12, 24))
        val mid = event("朋友生日", LocalDate.of(2027, 1, 11), type = EventType.BIRTHDAY, repeatYearly = true)
        val items = upcomingCountdowns(listOf(far, near, mid), today)
        assertEquals(
            listOf("明天的事", "朋友生日", "半年后的事"),
            items.map { it.event.title }
        )
    }

    @Test
    fun `today items read as today`() {
        val today = LocalDate.of(2027, 1, 11)
        val birthday = event(
            "朋友生日", LocalDate.of(2026, 1, 11),
            type = EventType.BIRTHDAY, repeatYearly = true
        )
        val items = upcomingCountdowns(listOf(birthday), today)
        assertEquals(0L, items[0].daysUntil)
        assertTrue(items[0].isToday)
        assertEquals("就是今天", countdownLabel(0L))
        assertEquals("今天是朋友生日", todayTitle(birthday))
    }

    @Test
    fun `same day tie puts birthday first`() {
        val today = LocalDate.of(2026, 12, 23)
        val normal = event("普通事项", LocalDate.of(2026, 12, 25), createdAt = 1L)
        val birthday = event(
            "朋友生日", LocalDate.of(2026, 12, 25),
            type = EventType.BIRTHDAY, repeatYearly = true, createdAt = 2L
        )
        val items = upcomingCountdowns(listOf(normal, birthday), today)
        assertEquals("朋友生日", items[0].event.title)
    }

    @Test
    fun `pinned item shows first even if farther away`() {
        val today = LocalDate.of(2026, 12, 23)
        val near = event("交周报", LocalDate.of(2026, 12, 28))
        val farPinned = event("朋友生日", LocalDate.of(2027, 1, 11), pinned = true)
        val items = upcomingCountdowns(listOf(near, farPinned), today)
        assertEquals("朋友生日", items.first().event.title)
    }

    @Test
    fun `countdown label styles`() {
        assertEquals("还有19天", countdownLabel(19, CountdownStyle.REMAIN))
        assertEquals("19天后", countdownLabel(19, CountdownStyle.AFTER))
        assertEquals("D-19", countdownLabel(19, CountdownStyle.DDAY))
        assertEquals("D-Day", countdownLabel(0, CountdownStyle.DDAY))
        assertEquals("就是今天", countdownLabel(0, CountdownStyle.AFTER))
    }

    @Test
    fun `import epoch day guard rejects wild values`() {
        assertTrue(isSaneEpochDay(LocalDate.of(2027, 1, 11).toEpochDay()))
        assertFalse(isSaneEpochDay(Long.MAX_VALUE))
        assertFalse(isSaneEpochDay(Long.MIN_VALUE))
        assertFalse(isSaneEpochDay(999999999999L))
        assertTrue(isSaneEpochDay(0L)) // 1970 is inside the sane 1900-2200 range
        assertFalse(isSaneEpochDay(LocalDate.of(1899, 12, 31).toEpochDay()))
        assertFalse(isSaneEpochDay(LocalDate.of(2201, 1, 1).toEpochDay()))
    }

    @Test
    fun `widget rows fit without clipping`() {
        // One-cell strip: exactly one row.
        assertEquals(1, maxWidgetRows(60f, true, false, true, true, false, 1f))
        // Default-ish 4x2 with header + birthday capsule + date line:
        // header eats most of it, one full row beats a clipped second.
        assertEquals(1, maxWidgetRows(160f, true, false, true, true, false, 1f))
        // Taller widget fits two, then more as it grows.
        assertEquals(2, maxWidgetRows(210f, true, false, true, true, false, 1f))
        assertTrue(maxWidgetRows(420f, true, false, true, true, false, 1f) >= 5)
        // No header / plain rows / no date line fits more.
        assertTrue(
            maxWidgetRows(210f, false, false, false, false, true, 1f) >
                maxWidgetRows(210f, true, false, true, true, false, 1f)
        )
        // Bigger font fits fewer rows, never zero.
        assertTrue(maxWidgetRows(210f, true, false, true, true, false, 1.3f) >= 1)
    }
}
