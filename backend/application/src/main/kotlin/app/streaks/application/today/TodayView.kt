package app.streaks.application.today

import app.streaks.domain.habit.Habit
import app.streaks.domain.habit.canIncrement
import app.streaks.domain.history.AgendaSection
import app.streaks.domain.history.DayCell
import app.streaks.domain.history.WeekProgress
import app.streaks.domain.history.currentStreak
import java.time.LocalDate

/** O Hoje de [date]: os hábitos, a agenda do dia e o progresso da semana que contém [date]. */
data class TodayView(
    val date: LocalDate,
    val items: List<TodayItem>,
    val sections: List<AgendaSection>,
    val weekSummary: WeekProgress,
)

data class TodayItem(
    val habit: Habit,
    val cell: DayCell,
    val due: Boolean,
    val currentStreak: Int,
    val week: List<DayCell>,
    val canIncrement: Boolean,
)
