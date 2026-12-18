package com.example.scheduler

import com.example.data.Weekday
import java.util.Calendar
import java.util.TimeZone

object ScheduleCalculator {

    /**
     * Calculates the next trigger timestamp (epoch millis) strictly after [nowMillis]
     * for the given [hour]:[minute] on any day included in [enabledDays].
     * Returns null if [enabledDays] is empty.
     */
    fun calculateNextTriggerMillis(
        nowMillis: Long,
        hour: Int,
        minute: Int,
        enabledDays: Set<Weekday>,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long? {
        if (enabledDays.isEmpty()) return null

        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)

        for (dayOffset in 0..7) {
            val candidate =
                Calendar.getInstance(timeZone).apply {
                    timeInMillis = nowMillis
                    add(Calendar.DAY_OF_YEAR, dayOffset)
                    set(Calendar.HOUR_OF_DAY, safeHour)
                    set(Calendar.MINUTE, safeMinute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }

            if (candidate.timeInMillis <= nowMillis) {
                continue
            }

            val candidateWeekday = Weekday.fromCalendarDay(candidate.get(Calendar.DAY_OF_WEEK))
            if (candidateWeekday != null && candidateWeekday in enabledDays) {
                return candidate.timeInMillis
            }
        }

        return null
    }
}
