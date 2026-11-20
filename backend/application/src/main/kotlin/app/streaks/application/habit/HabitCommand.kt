package app.streaks.application.habit

import app.streaks.domain.habit.Checklist
import app.streaks.domain.habit.Goal
import app.streaks.domain.habit.HabitKind
import app.streaks.domain.habit.Schedule
import app.streaks.domain.habit.Substep
import app.streaks.domain.habit.SubstepId
import java.util.UUID

data class HabitCommand(
    val name: String,
    val icon: String,
    val color: String,
    val category: String,
    val kind: HabitKind,
    val schedule: Schedule,
    val goal: Goal,
    val checklistTitles: List<String>?,
    val checklistRequired: Int?,
    val description: String = "",
    val allowExtra: Boolean = false,
) {
    /** Monta o checklist reaproveitando o id das etapas que mantêm o mesmo título. */
    internal fun checklist(previous: Checklist? = null): Checklist? {
        val titles = checklistTitles?.map { it.trim() }?.takeIf { it.isNotEmpty() } ?: return null
        val known = previous?.steps?.associateBy { it.title }.orEmpty()
        return Checklist(
            titles.map { title -> Substep(known[title]?.id ?: SubstepId(UUID.randomUUID().toString()), title) },
            checklistRequired,
        )
    }
}
