package app.streaks.domain.history

import app.streaks.domain.habit.Habit
import app.streaks.domain.habit.TimeSlot
import app.streaks.domain.shared.HabitId
import app.streaks.domain.shared.SubstepId
import java.time.LocalTime

enum class AgendaSectionKind { ANYTIME, TIMED, OFF_DAY }

data class AgendaInput(val habit: Habit, val due: Boolean, val checkedSteps: Set<SubstepId>)

data class AgendaRow(val habitId: HabitId, val stepId: SubstepId?, val slot: TimeSlot?, val stepDone: Boolean?)

data class AgendaSection(val kind: AgendaSectionKind, val start: LocalTime?, val rows: List<AgendaRow>)

/**
 * Disposição da agenda do dia: ANYTIME, TIMED por início crescente e OFF_DAY; seção vazia não aparece.
 * Dentro de cada seção, as linhas seguem `sortOrder` do hábito e depois a posição da etapa. Horário só organiza,
 * não altera regra alguma.
 */
fun agendaOf(inputs: List<AgendaInput>): List<AgendaSection> {
    val anytime = mutableListOf<AgendaRow>()
    val timed = sortedMapOf<LocalTime, MutableList<AgendaRow>>()
    val offDay = mutableListOf<AgendaRow>()

    inputs.sortedBy { it.habit.sortOrder }.forEach { input ->
        val habit = input.habit
        if (!input.due) {
            offDay += AgendaRow(habit.id, null, null, null)
            return@forEach
        }
        val steps = habit.checklist?.steps
        when {
            steps != null && steps.any { it.time != null } -> steps.forEach { step ->
                val row = AgendaRow(habit.id, step.id, step.time, step.id in input.checkedSteps)
                val slot = step.time
                if (slot == null) anytime += row else timed.getOrPut(slot.start) { mutableListOf() } += row
            }
            steps != null || habit.times.isEmpty() -> anytime += AgendaRow(habit.id, null, null, null)
            else -> habit.times.forEach { slot ->
                timed.getOrPut(slot.start) { mutableListOf() } += AgendaRow(habit.id, null, slot, null)
            }
        }
    }

    return buildList {
        if (anytime.isNotEmpty()) add(AgendaSection(AgendaSectionKind.ANYTIME, null, anytime))
        timed.forEach { (start, rows) -> add(AgendaSection(AgendaSectionKind.TIMED, start, rows)) }
        if (offDay.isNotEmpty()) add(AgendaSection(AgendaSectionKind.OFF_DAY, null, offDay))
    }
}
