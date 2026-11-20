package app.streaks.application.today

import app.streaks.application.entry.EntryRepository
import app.streaks.application.habit.HabitRepository
import app.streaks.application.shared.historyOf
import app.streaks.application.shared.require
import app.streaks.domain.habit.canIncrement
import app.streaks.domain.habit.lookbackDays
import app.streaks.domain.history.HabitHistory
import app.streaks.domain.history.currentStreakOrNull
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
        val from = today.minusDays(WINDOW_DAYS)
        val ids = all.map { it.id }
        val recent = entries.listForHabits(user.id, ids, from)
        val firstDays = entries.firstDays(user.id, ids)
        val items = all.map { habit ->
            // Só a janela recente; o histórico completo só quando a agenda olha mais longe que ela
            // ou quando a sequência atravessa a janela inteira.
            var history = if (habit.schedule.lookbackDays() >= WINDOW_DAYS) null
            else HabitHistory(habit, recent[habit.id].orEmpty(), user.weekStart, today, loadedFrom = from, firstEntry = firstDays[habit.id])
            val streak = history?.currentStreakOrNull()
                ?: historyOf(habit, entries.list(user.id, habit.id), user, clock).also { history = it }.currentStreak()
            val h = history!!
            TodayItem(
                habit = habit,
                cell = h.cell(today),
                due = h.isDueToday(),
                currentStreak = streak,
                week = h.cells(today.minusDays(6), today),
                canIncrement = habit.canIncrement(h.entryOn(today), today),
            )
        }.sortedWith(compareBy({ !it.due }, { it.habit.sortOrder }))
        return TodayView(today, items)
    }

    companion object {
        /** Quantos dias o Hoje carrega por hábito antes de recorrer ao histórico completo. */
        const val WINDOW_DAYS = 400L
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
