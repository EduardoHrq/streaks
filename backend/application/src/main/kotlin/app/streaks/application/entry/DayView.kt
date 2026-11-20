package app.streaks.application.entry

import app.streaks.domain.habit.canIncrement
import app.streaks.domain.history.DayCell
import app.streaks.domain.history.currentStreak
import app.streaks.domain.shared.HabitId
import java.time.LocalDate

data class DayView(val habitId: HabitId, val cell: DayCell, val currentStreak: Int, val canIncrement: Boolean)
