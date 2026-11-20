package app.streaks.application.today

import app.streaks.application.entry.EntryRepository
import app.streaks.application.habit.HabitRepository
import app.streaks.application.shared.historyOf
import app.streaks.application.shared.require
import app.streaks.domain.habit.canIncrement
import app.streaks.domain.history.DayCell
import app.streaks.domain.history.HabitStats
import app.streaks.domain.history.currentStreak
import app.streaks.domain.history.stats
import app.streaks.domain.shared.DomainError
import app.streaks.domain.shared.ErrorCode
import app.streaks.domain.shared.HabitId
import app.streaks.domain.user.User
import java.time.Clock
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class GetToday(private val habits: HabitRepository, private val entries: EntryRepository, private val clock: Clock) {
    operator fun invoke(user: User): TodayView {
        val today = user.today(clock)
        val all = habits.list(user.id)
        val byHabit = entries.listForHabits(user.id, all.map { it.id })
        val items = all.map { habit ->
            val history = historyOf(habit, byHabit[habit.id].orEmpty(), user, clock)
            TodayItem(
                habit = habit,
                cell = history.cell(today),
                due = history.isDueToday(),
                currentStreak = history.currentStreak(),
                week = history.cells(today.minusDays(6), today),
                canIncrement = habit.canIncrement(history.entryOn(today), today),
            )
        }.sortedWith(compareBy({ !it.due }, { it.habit.sortOrder }))
        return TodayView(today, items)
    }
}

class GetHabitHistory(private val habits: HabitRepository, private val entries: EntryRepository, private val clock: Clock) {
    operator fun invoke(user: User, id: HabitId, from: LocalDate, to: LocalDate): List<DayCell> {
        val habit = habits.require(user, id)
        val days = ChronoUnit.DAYS.between(from, to) + 1
        if (days < 1 || days > MAX_DAYS) throw DomainError.Invalid("range", ErrorCode.HISTORY_RANGE, "must be 1..$MAX_DAYS days")
        return historyOf(habit, entries.list(user.id, habit.id), user, clock).cells(from, to)
    }

    companion object {
        const val MAX_DAYS = 400
    }
}

class GetHabitStats(private val habits: HabitRepository, private val entries: EntryRepository, private val clock: Clock) {
    operator fun invoke(user: User, id: HabitId): HabitStats {
        val habit = habits.require(user, id)
        return historyOf(habit, entries.list(user.id, habit.id), user, clock).stats()
    }
}
