package app.streaks.application.habit

import app.streaks.domain.habit.DayCell
import app.streaks.domain.habit.Habit
import app.streaks.domain.habit.HabitId
import app.streaks.domain.habit.SubstepId
import java.time.LocalDate

data class TodayView(val date: LocalDate, val items: List<TodayItem>)

data class TodayItem(
    val habit: Habit,
    val cell: DayCell,
    val due: Boolean,
    val currentStreak: Int,
    val checkedSteps: Set<SubstepId>,
    val canIncrement: Boolean,
)

data class DayView(val habitId: HabitId, val cell: DayCell, val currentStreak: Int, val canIncrement: Boolean)
