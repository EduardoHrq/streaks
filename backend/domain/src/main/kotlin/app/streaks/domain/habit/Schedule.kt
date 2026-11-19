package app.streaks.domain.habit

import java.time.DayOfWeek
import java.time.LocalDate

enum class ScheduleUnit { DAYS, WEEKS, MONTHS }

sealed interface Schedule {
    data object Daily : Schedule

    data class TimesPerWeek(val times: Int) : Schedule {
        init { check(times in 1..7, "schedule") { "times per week must be 1..7" } }
    }

    data class TimesPerMonth(val times: Int) : Schedule {
        init { check(times in 1..31, "schedule") { "times per month must be 1..31" } }
    }

    data class Weekdays(val days: Set<DayOfWeek>) : Schedule {
        init { check(days.isNotEmpty(), "schedule") { "at least one weekday" } }
    }

    data class EveryN(
        val every: Int,
        val unit: ScheduleUnit,
        val start: LocalDate,
        val fromLastDone: Boolean = false,
        val monthWeekday: Boolean = false,
    ) : Schedule {
        init {
            check(every >= 1, "schedule") { "every must be >= 1" }
            check(!monthWeekday || unit == ScheduleUnit.MONTHS, "schedule") { "monthWeekday requires MONTHS" }
        }
    }
}
