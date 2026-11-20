package app.streaks.application.habit

import app.streaks.application.port.EntryRepository
import app.streaks.application.port.HabitRepository
import app.streaks.domain.habit.DomainError
import app.streaks.domain.habit.Entry
import app.streaks.domain.habit.Habit
import app.streaks.domain.habit.HabitHistory
import app.streaks.domain.habit.HabitId
import app.streaks.domain.habit.canIncrement
import app.streaks.domain.habit.currentStreak
import app.streaks.domain.user.User
import java.time.Clock
import java.time.LocalDate

internal fun HabitRepository.require(user: User, id: HabitId): Habit =
    find(user.id, id) ?: throw DomainError.NotFound("habit")

internal fun historyOf(habit: Habit, entries: List<Entry>, user: User, clock: Clock) =
    HabitHistory(habit, entries, user.weekStart, user.today(clock))

internal fun EntryRepository.dayView(habit: Habit, day: LocalDate, user: User, clock: Clock): DayView {
    val history = historyOf(habit, list(habit.id), user, clock)
    return DayView(habit.id, history.cell(day), history.currentStreak(), habit.canIncrement(history.entryOn(day), day))
}

internal fun requireNotFuture(day: LocalDate, user: User, clock: Clock) {
    if (day.isAfter(user.today(clock))) throw DomainError.FutureDate(day)
}
