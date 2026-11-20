package app.streaks.application.today

import app.streaks.domain.habit.Habit
import app.streaks.domain.habit.canIncrement
import app.streaks.domain.history.DayCell
import app.streaks.domain.history.currentStreak
import java.time.LocalDate

data class TodayView(val date: LocalDate, val items: List<TodayItem>)

data class TodayItem(
    val habit: Habit,
    val cell: DayCell,
    val due: Boolean,
    val currentStreak: Int,
    val week: List<DayCell>,
    val canIncrement: Boolean,
)
