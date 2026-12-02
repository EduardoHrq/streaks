package app.streaks.domain.habit

import app.streaks.domain.shared.ErrorCode
import app.streaks.domain.shared.HabitId
import app.streaks.domain.shared.UserId
import app.streaks.domain.shared.check
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate

data class Habit(
    val id: HabitId,
    val userId: UserId,
    val name: String,
    val icon: String,
    val color: String,
    val category: String,
    val kind: HabitKind,
    val schedule: Schedule,
    val goal: Goal,
    val checklist: Checklist?,
    val goalHistory: List<GoalChange>,
    val sortOrder: Int,
    val createdOn: LocalDate,
    val archivedAt: Instant?,
    val version: Long,
    val description: String = "",
    val allowExtra: Boolean = false,
    val times: List<TimeSlot> = emptyList(),
) {
    init {
        check(name.isNotBlank() && name.length <= 80, "name", ErrorCode.HABIT_NAME_LENGTH) { "name must be 1..80 chars" }
        check(category.length <= 40, "category", ErrorCode.HABIT_CATEGORY_LENGTH) { "category too long" }
        check(checklist == null || kind == HabitKind.POSITIVE, "checklist", ErrorCode.HABIT_CHECKLIST_KIND) { "checklist only for POSITIVE habits" }
        check(kind != HabitKind.NEGATIVE || goal == Goal.SINGLE, "goal", ErrorCode.HABIT_NEGATIVE_GOAL) { "NEGATIVE habits have no goal" }
        check(description.length <= 500, "description", ErrorCode.HABIT_DESCRIPTION_LENGTH) { "description too long" }
        check(!allowExtra || (kind == HabitKind.QUANTITATIVE && goal.mode != GoalMode.ANY_AMOUNT), "allowExtra", ErrorCode.HABIT_ALLOW_EXTRA_MODE) {
            "allowExtra only for QUANTITATIVE habits with REACH or AT_MOST"
        }
        check(times.size <= MAX_TIMES, "times", ErrorCode.HABIT_TIMES_COUNT) { "at most $MAX_TIMES times" }
        check(times.map { it.start }.toSet().size == times.size, "times", ErrorCode.HABIT_TIMES_DUPLICATE) { "duplicate start times" }
        check(checklist == null || times.isEmpty(), "times", ErrorCode.HABIT_TIMES_CHECKLIST) { "times live on checklist steps" }
        times.forEachIndexed { i, slot ->
            check(TimeSlot.isValidDuration(slot.durationMinutes), "times[$i].durationMinutes", ErrorCode.TIME_DURATION_RANGE) {
                "duration must be 1..${TimeSlot.MAX_DURATION_MINUTES} minutes"
            }
        }
    }

    fun changeTarget(newTarget: BigDecimal, effectiveFrom: LocalDate): Habit {
        val sameDay = goalHistory.lastOrNull()?.takeIf { it.validFrom == effectiveFrom }
        val previous = sameDay?.previousTarget ?: goal.target
        val history = goalHistory.filterNot { it.validFrom == effectiveFrom } +
            GoalChange(effectiveFrom, newTarget, previous)
        return copy(goal = goal.copy(target = newTarget), goalHistory = history)
    }

    companion object {
        const val MAX_TIMES = 6
        const val MAX_ICON = 40
        private val COLOR = Regex("^#([0-9a-fA-F]{3}|[0-9a-fA-F]{6})$")
        private val ICON = Regex("^[a-z0-9]+(-[a-z0-9]+)*$")

        /**
         * Cor e ícone vão parar em `style` e na escolha do ícone no front: só formatos fechados, venha o valor do
         * formulário ou de uma chamada direta à API. Valida o que ENTRA (criar e editar), não o que é lido do banco,
         * para um valor antigo fora do formato não impedir o hábito de abrir.
         */
        fun checkAppearance(icon: String, color: String) {
            check(COLOR.matches(color), "color", ErrorCode.HABIT_COLOR_FORMAT) { "color must be #rgb or #rrggbb" }
            check(icon.length <= MAX_ICON && ICON.matches(icon), "icon", ErrorCode.HABIT_ICON_FORMAT) {
                "icon must be 1..$MAX_ICON chars of a-z, 0-9 and '-'"
            }
        }

        fun create(
            id: HabitId,
            userId: UserId,
            name: String,
            icon: String,
            color: String,
            category: String,
            kind: HabitKind,
            schedule: Schedule,
            goal: Goal,
            checklist: Checklist?,
            sortOrder: Int,
            createdOn: LocalDate,
            description: String = "",
            allowExtra: Boolean = false,
            times: List<TimeSlot> = emptyList(),
        ): Habit {
            checkAppearance(icon, color)
            return Habit(
                id = id,
                userId = userId,
                name = name.trim(),
                icon = icon,
                color = color,
                category = category.trim(),
                kind = kind,
                schedule = schedule,
                goal = if (kind == HabitKind.NEGATIVE) Goal.SINGLE else goal,
                checklist = checklist,
                goalHistory = emptyList(),
                sortOrder = sortOrder,
                createdOn = createdOn,
                archivedAt = null,
                version = 0,
                description = description.trim(),
                allowExtra = allowExtra,
                times = times.sortedBy { it.start },
            )
        }
    }
}
