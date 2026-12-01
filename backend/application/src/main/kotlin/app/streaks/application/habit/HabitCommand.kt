package app.streaks.application.habit

import app.streaks.domain.habit.Checklist
import app.streaks.domain.habit.Goal
import app.streaks.domain.habit.HabitKind
import app.streaks.domain.habit.Schedule
import app.streaks.domain.habit.Substep
import app.streaks.domain.habit.TimeSlot
import app.streaks.domain.shared.DomainError
import app.streaks.domain.shared.ErrorCode
import app.streaks.domain.shared.SubstepId
import java.util.UUID

/** Uma etapa como chega do formulário: com [id] é uma etapa existente (talvez renomeada), sem [id] é nova. */
data class StepInput(val id: String?, val title: String, val time: TimeSlot? = null)

data class HabitCommand(
    val name: String,
    val icon: String,
    val color: String,
    val category: String,
    val kind: HabitKind,
    val schedule: Schedule,
    val goal: Goal,
    val checklistSteps: List<StepInput>?,
    val checklistRequired: Int?,
    val description: String = "",
    val allowExtra: Boolean = false,
    val times: List<TimeSlot> = emptyList(),
) {
    /** Monta o checklist mantendo a identidade das etapas que vêm com id, para o histórico continuar valendo. */
    internal fun checklist(previous: Checklist? = null): Checklist? {
        val steps = checklistSteps?.takeIf { it.isNotEmpty() } ?: return null
        val known = previous?.steps?.map { it.id.value }?.toSet().orEmpty()
        return Checklist(
            steps.map { step ->
                val id = step.id?.also {
                    if (it !in known) throw DomainError.Invalid("checklist.steps", ErrorCode.CHECKLIST_STEPS_UNKNOWN_ID, "unknown step id")
                } ?: UUID.randomUUID().toString()
                Substep(SubstepId(id), step.title.trim(), step.time)
            },
            checklistRequired,
        )
    }
}
