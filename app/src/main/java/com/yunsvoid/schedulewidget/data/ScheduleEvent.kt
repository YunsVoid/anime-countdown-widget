package com.yunsvoid.schedulewidget.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Event types. Stored as plain strings to keep the schema simple. */
object EventType {
    const val NORMAL = "NORMAL"
    const val BIRTHDAY = "BIRTHDAY"
}

/** Color keys. Mapped to actual colors in the UI / widget layer. */
object EventColor {
    const val BLUE = "BLUE"
    const val PINK = "PINK"
    const val GREEN = "GREEN"
    const val ORANGE = "ORANGE"
    const val PURPLE = "PURPLE"

    val ALL = listOf(BLUE, PINK, GREEN, ORANGE, PURPLE)
}

/**
 * One user-added countdown item. Date-only by design: the widget is a
 * countdown list, not a daily agenda, so there is no time-of-day.
 */
@Entity(tableName = "schedule_events")
data class ScheduleEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val note: String = "",
    /** Target date as [LocalDate.toEpochDay]. */
    val dateEpochDay: Long,
    val type: String = EventType.NORMAL,
    val color: String = EventColor.BLUE,
    val repeatYearly: Boolean = false,
    /** Optional emoji icon chosen by the user; blank = default. */
    val icon: String = "",
    /** Pinned items show first in the widget even if farther away. */
    val pinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    val date: LocalDate get() = LocalDate.ofEpochDay(dateEpochDay)
    val isBirthday: Boolean get() = type == EventType.BIRTHDAY
    val displayIcon: String get() = icon.ifBlank { if (isBirthday) "🎂" else "" }
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedule_events ORDER BY dateEpochDay ASC, createdAt ASC")
    fun observeAll(): Flow<List<ScheduleEvent>>

    @Query("SELECT * FROM schedule_events ORDER BY dateEpochDay ASC, createdAt ASC")
    suspend fun getAll(): List<ScheduleEvent>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(event: ScheduleEvent): Long

    @Delete
    suspend fun delete(event: ScheduleEvent)
}

/** Emoji icon choices for the editor. */
object EventIcon {
    val ALL = listOf("", "🎂", "📝", "✈️", "❤️", "⭐", "🎓", "💼", "🎮")
}
