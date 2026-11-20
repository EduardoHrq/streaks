package app.streaks.domain.habit

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * Se o hábito é devido em [day]. [lastDoneBefore] devolve o último dia feito antes de um dia;
 * só é usado por [Schedule.EveryN] com `fromLastDone`.
 */
fun Schedule.isScheduledOn(day: LocalDate, lastDoneBefore: (LocalDate) -> LocalDate?): Boolean = when (this) {
    Schedule.Daily, is Schedule.TimesPerWeek, is Schedule.TimesPerMonth -> true
    is Schedule.Weekdays -> day.dayOfWeek in days
    is Schedule.EveryN -> everyN(day, lastDoneBefore)
}

private fun Schedule.EveryN.everyN(day: LocalDate, lastDoneBefore: (LocalDate) -> LocalDate?): Boolean {
    if (day.isBefore(start)) return false
    if (fromLastDone) {
        val last = lastDoneBefore(day)?.takeUnless { it.isBefore(start) } ?: return true
        return !day.isBefore(nextAfter(last))
    }
    return when (unit) {
        ScheduleUnit.DAYS -> ChronoUnit.DAYS.between(start, day) % every == 0L
        ScheduleUnit.WEEKS -> ChronoUnit.DAYS.between(start, day) % (7L * every) == 0L
        ScheduleUnit.MONTHS -> {
            val months = ChronoUnit.MONTHS.between(YearMonth.from(start), YearMonth.from(day))
            months % every == 0L && (if (monthWeekday) sameWeekdaySlot(day) else sameDayOfMonth(day))
        }
    }
}

private fun Schedule.EveryN.nextAfter(done: LocalDate): LocalDate = when (unit) {
    ScheduleUnit.DAYS -> done.plusDays(every.toLong())
    ScheduleUnit.WEEKS -> done.plusWeeks(every.toLong())
    ScheduleUnit.MONTHS -> done.plusMonths(every.toLong())
}

private fun Schedule.EveryN.sameDayOfMonth(day: LocalDate): Boolean =
    day.dayOfMonth == minOf(start.dayOfMonth, day.lengthOfMonth())

private fun Schedule.EveryN.sameWeekdaySlot(day: LocalDate): Boolean {
    if (day.dayOfWeek != start.dayOfWeek) return false
    val nth = (start.dayOfMonth - 1) / 7
    return if (nth < 4) (day.dayOfMonth - 1) / 7 == nth else day.dayOfMonth + 7 > day.lengthOfMonth()
}

/**
 * Quantos dias para trás a agenda precisa olhar para decidir um dia: o tamanho do período ou do intervalo.
 * Quem carrega só uma janela do histórico usa isto para saber se a janela basta.
 */
fun Schedule.lookbackDays(): Int = when (this) {
    Schedule.Daily -> 1
    is Schedule.Weekdays, is Schedule.TimesPerWeek -> 7
    is Schedule.TimesPerMonth -> 31
    is Schedule.EveryN -> when (unit) {
        ScheduleUnit.DAYS -> every
        ScheduleUnit.WEEKS -> 7 * every
        ScheduleUnit.MONTHS -> 31 * every
    }
}
