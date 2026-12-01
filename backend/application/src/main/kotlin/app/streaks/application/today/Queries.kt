package app.streaks.application.today

import app.streaks.application.entry.EntryRepository
import app.streaks.application.habit.HabitRepository
import app.streaks.application.shared.historyOf
import app.streaks.application.shared.require
import app.streaks.domain.habit.canIncrement
import app.streaks.domain.habit.lookbackDays
import app.streaks.domain.history.AgendaInput
import app.streaks.domain.history.HabitHistory
import app.streaks.domain.history.agendaOf
import app.streaks.domain.history.weekProgress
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
import java.time.temporal.TemporalAdjusters

class GetToday(private val habits: HabitRepository, private val entries: EntryRepository, private val clock: Clock) {
    /** O Hoje de [date] (padrão: hoje no fuso do usuário). A sequência atual é sempre a de hoje. */
    operator fun invoke(user: User, date: LocalDate? = null): TodayView {
        val today = user.today(clock)
        val day = date ?: today
        val all = habits.list(user.id)
        val from = minOf(day, today).minusDays(WINDOW_DAYS)
        val ids = all.map { it.id }
        val recent = entries.listForHabits(user.id, ids, from)
        val firstDays = entries.firstDays(user.id, ids)
        val histories = all.map { habit ->
            // Só a janela recente; o histórico completo só quando a agenda olha mais longe que ela (contando
            // os 6 dias da semana antes de [day]) ou quando a sequência atravessa a janela inteira.
            val partial = if (habit.schedule.lookbackDays() + WEEK_BEFORE >= WINDOW_DAYS) null
            else HabitHistory(habit, recent[habit.id].orEmpty(), user.weekStart, today, loadedFrom = from, firstEntry = firstDays[habit.id])
            val streak = partial?.currentStreakOrNull()
            val history = if (streak != null) partial else historyOf(habit, entries.list(user.id, habit.id), user, clock)
            history to (streak ?: history.currentStreak())
        }
        val items = histories.map { (h, streak) ->
            TodayItem(
                habit = h.habit,
                cell = h.cell(day),
                due = h.isDueOn(day),
                currentStreak = streak,
                week = h.cells(day.minusDays(WEEK_BEFORE), day),
                canIncrement = !day.isAfter(today) && h.habit.canIncrement(h.entryOn(day), day),
            )
        }.sortedWith(compareBy({ !it.due }, { it.habit.sortOrder }))
        val sections = agendaOf(items.map { AgendaInput(it.habit, it.due, it.cell.steps) })
        val weekFirst = day.with(TemporalAdjusters.previousOrSame(user.weekStart))
        val weekDays = (0L..WEEK_BEFORE).map { weekFirst.plusDays(it) }
        val weekSummary = weekProgress(histories.map { it.first }, weekDays, today)
        return TodayView(day, items, sections, weekSummary)
    }

    companion object {
        /** Quantos dias o Hoje carrega por hábito antes de recorrer ao histórico completo. */
        const val WINDOW_DAYS = 400L

        /** A semana mostrada vai de 6 dias antes de `date` até ele. */
        private const val WEEK_BEFORE = 6L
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
