package app.streaks.application.shared

import app.streaks.application.entry.DayView
import app.streaks.application.entry.EntryRepository
import app.streaks.application.habit.HabitRepository
import app.streaks.domain.entry.Entry
import app.streaks.domain.habit.Habit
import app.streaks.domain.habit.canIncrement
import app.streaks.domain.history.HabitHistory
import app.streaks.domain.history.currentStreak
import app.streaks.domain.shared.DomainError
import app.streaks.domain.shared.HabitId
import app.streaks.domain.user.User
import java.time.Clock
import java.time.LocalDate

internal fun HabitRepository.require(user: User, id: HabitId): Habit =
    find(user.id, id) ?: throw DomainError.NotFound("habit")

internal fun historyOf(habit: Habit, entries: List<Entry>, user: User, clock: Clock) =
    HabitHistory(habit, entries, user.weekStart, user.today(clock))

internal fun EntryRepository.dayView(habit: Habit, day: LocalDate, user: User, clock: Clock): DayView {
    val history = historyOf(habit, list(user.id, habit.id), user, clock)
    return DayView(habit.id, history.cell(day), history.currentStreak(), habit.canIncrement(history.entryOn(day), day))
}

internal fun requireNotFuture(day: LocalDate, user: User, clock: Clock) {
    if (day.isAfter(user.today(clock))) throw DomainError.FutureDate(day)
}
