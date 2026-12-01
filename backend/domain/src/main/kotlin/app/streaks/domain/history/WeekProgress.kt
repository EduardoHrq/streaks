package app.streaks.domain.history

import app.streaks.domain.habit.isDailyLimit
import app.streaks.domain.habit.isDoneEntry
import java.time.LocalDate

/** Progresso de um dia (0..1); `null` quando nenhum hábito entra na conta. */
data class DayProgress(val date: LocalDate, val progress: Double?)

/** Os dias pedidos e o progresso deles juntos, só até hoje; `null` quando nada entra na conta. */
data class WeekProgress(val days: List<DayProgress>, val progress: Double?)

/**
 * Quanto o hábito vale no progresso de [day] (0..1), ou `null` quando fica fora da conta (spec 8.2).
 * Hábitos por período só contam nos dias em que foram feitos. Hoje, "Evitar" sem recaída e "No máximo"
 * dentro do limite valem 1, porque estão cumpridos até agora.
 */
fun HabitHistory.progressValueOn(day: LocalDate): Double? {
    if (day.isAfter(today) || !isDueOn(day)) return null
    val cell = cell(day)
    when (cell.state) {
        DayState.OFF, DayState.COVERED, DayState.BEFORE_START, DayState.FUTURE -> return null
        else -> Unit
    }
    if (periodTimes() != null) return if (cell.state == DayState.DONE) 1.0 else null
    if (day == today && habit.isDailyLimit()) {
        val entry = entryOn(day) ?: return 0.0
        if (habit.isDoneEntry(entry)) return 1.0
    }
    return when (cell.state) {
        DayState.DONE -> 1.0
        DayState.PARTIAL -> cell.progress?.fraction ?: 0.0
        else -> 0.0
    }
}

/** Progresso de cada dia de [weekDays] e da semana, juntando todos os hábito-dia até [today]. */
fun weekProgress(histories: List<HabitHistory>, weekDays: List<LocalDate>, today: LocalDate): WeekProgress {
    val valuesByDay = weekDays.associateWith { day -> histories.mapNotNull { it.progressValueOn(day) } }
    val days = weekDays.map { DayProgress(it, valuesByDay.getValue(it).averageOrNull()) }
    val pooled = weekDays.filter { !it.isAfter(today) }.flatMap { valuesByDay.getValue(it) }
    return WeekProgress(days, pooled.averageOrNull())
}

private fun List<Double>.averageOrNull(): Double? = if (isEmpty()) null else average()
