package app.streaks.domain.habit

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
) {
    init {
        check(name.isNotBlank() && name.length <= 80, "name", ErrorCode.HABIT_NAME_LENGTH) { "name must be 1..80 chars" }
        check(category.length <= 40, "category", ErrorCode.HABIT_CATEGORY_LENGTH) { "category too long" }
        check(checklist == null || kind == HabitKind.POSITIVE, "checklist", ErrorCode.HABIT_CHECKLIST_KIND) { "checklist only for POSITIVE habits" }
        check(kind != HabitKind.NEGATIVE || goal == Goal.SINGLE, "goal", ErrorCode.HABIT_NEGATIVE_GOAL) { "NEGATIVE habits have no goal" }
    }

    fun changeTarget(newTarget: BigDecimal, effectiveFrom: LocalDate): Habit {
        val sameDay = goalHistory.lastOrNull()?.takeIf { it.validFrom == effectiveFrom }
        val previous = sameDay?.previousTarget ?: goal.target
        val history = goalHistory.filterNot { it.validFrom == effectiveFrom } +
            GoalChange(effectiveFrom, newTarget, previous)
        return copy(goal = goal.copy(target = newTarget), goalHistory = history)
    }

    companion object {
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
        ): Habit = Habit(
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
        )
    }
}
