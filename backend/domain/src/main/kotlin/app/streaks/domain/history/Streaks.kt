package app.streaks.domain.history

import app.streaks.domain.habit.HabitKind
import app.streaks.domain.habit.Schedule
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

private const val MAX_DAYS = 3650L

fun HabitHistory.currentStreak(): Int =
    checkNotNull(currentStreakOrNull()) { "a sequência passa do que foi carregado; carregue o histórico completo" }

/**
 * A sequência atual, ou null quando ela continua para antes de [HabitHistory.loadedFrom]:
 * nesse caso só o histórico completo diz quanto ela vale.
 */
fun HabitHistory.currentStreakOrNull(): Int? = when {
    habit.kind == HabitKind.NEGATIVE -> cleanRunBack()
    periodTimes() != null -> periodsBack()
    else -> dueRunBack()
}

fun HabitHistory.longestStreak(): Int = when {
    habit.kind == HabitKind.NEGATIVE -> bestRun { isCompletedOn(it) }
    periodTimes() != null -> bestPeriodRun()
    else -> bestRun(skip = { !countsAsDue(it) }) { satisfiedOn(it) }
}

internal fun HabitHistory.satisfiedOn(day: LocalDate): Boolean = isCompletedOn(day) || isCoveredOn(day)

/**
 * Dia que vale como "devido" para sequência e estatísticas: o agendado, ou, em "a partir da última vez",
 * qualquer dia feito (fazer antes do prazo também conta).
 */
internal fun HabitHistory.countsAsDue(day: LocalDate): Boolean =
    isScheduled(day) || ((habit.schedule as? Schedule.EveryN)?.fromLastDone == true && isCompletedOn(day))

private fun HabitHistory.floor(): LocalDate = maxOf(startedAt, today.minusDays(MAX_DAYS))

private fun HabitHistory.cleanRunBack(): Int? {
    var streak = 0
    var day = today
    while (!day.isBefore(floor())) {
        if (isUnknown(day)) return null
        if (!isNeutral(day)) {
            if (isCompletedOn(day)) streak++ else break
        }
        day = day.minusDays(1)
    }
    return streak
}

private fun HabitHistory.dueRunBack(): Int? {
    var streak = 0
    var day = today
    while (!day.isBefore(floor())) {
        if (isUnknown(day)) return null
        if (!isNeutral(day) && countsAsDue(day)) {
            when {
                satisfiedOn(day) -> streak++
                day == today -> Unit
                else -> break
            }
        }
        day = day.minusDays(1)
    }
    return streak
}

private fun HabitHistory.bestRun(skip: (LocalDate) -> Boolean = { false }, counts: (LocalDate) -> Boolean): Int {
    var best = 0
    var run = 0
    var day = floor()
    while (!day.isAfter(today)) {
        if (!isNeutral(day) && !skip(day)) {
            when {
                counts(day) -> { run++; best = maxOf(best, run) }
                day == today -> Unit
                else -> run = 0
            }
        }
        day = day.plusDays(1)
    }
    return best
}

private fun HabitHistory.periodStart(day: LocalDate): LocalDate = when (habit.schedule) {
    is Schedule.TimesPerMonth -> day.withDayOfMonth(1)
    else -> day.with(TemporalAdjusters.previousOrSame(weekStart))
}

private fun HabitHistory.previousPeriod(start: LocalDate): LocalDate = when (habit.schedule) {
    is Schedule.TimesPerMonth -> start.minusMonths(1)
    else -> start.minusWeeks(1)
}

private fun HabitHistory.nextPeriod(start: LocalDate): LocalDate = when (habit.schedule) {
    is Schedule.TimesPerMonth -> start.plusMonths(1)
    else -> start.plusWeeks(1)
}

private fun HabitHistory.satisfied(periodStart: LocalDate): Boolean = doneInPeriod(periodStart) >= periodTimes()!!

private fun HabitHistory.periodsBack(): Int? {
    val first = periodStart(floor())
    var start = periodStart(today)
    if (isUnknown(start)) return null
    var streak = if (satisfied(start)) 1 else 0
    start = previousPeriod(start)
    while (!start.isBefore(first)) {
        if (isUnknown(start)) return null
        if (!satisfied(start)) break
        streak++
        start = previousPeriod(start)
    }
    return streak
}

private fun HabitHistory.bestPeriodRun(): Int {
    val current = periodStart(today)
    var start = periodStart(floor())
    var best = 0
    var run = 0
    while (!start.isAfter(current)) {
        if (satisfied(start)) { run++; best = maxOf(best, run) } else if (start != current) run = 0
        start = nextPeriod(start)
    }
    return best
}
