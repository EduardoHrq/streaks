package app.streaks.application.habit

import app.streaks.application.shared.require
import app.streaks.domain.habit.Goal
import app.streaks.domain.habit.Habit
import app.streaks.domain.habit.HabitKind
import app.streaks.domain.habit.targetOn
import app.streaks.domain.shared.DomainError
import app.streaks.domain.shared.HabitId
import app.streaks.domain.user.User
import java.time.Clock
import java.util.UUID

class CreateHabit(private val habits: HabitRepository, private val clock: Clock) {
    operator fun invoke(user: User, cmd: HabitCommand): Habit {
        val habit = Habit.create(
            id = HabitId(UUID.randomUUID()),
            userId = user.id,
            name = cmd.name,
            icon = cmd.icon,
            color = cmd.color,
            category = cmd.category,
            kind = cmd.kind,
            schedule = cmd.schedule,
            goal = cmd.goal,
            checklist = cmd.checklist(),
            sortOrder = habits.list(user.id, includeArchived = true).size,
            createdOn = user.today(clock),
            description = cmd.description,
            allowExtra = cmd.allowExtra,
            times = cmd.times,
        )
        habits.insert(habit)
        return habit
    }
}

class UpdateHabit(private val habits: HabitRepository, private val clock: Clock) {
    operator fun invoke(user: User, id: HabitId, version: Long, cmd: HabitCommand): Habit {
        val current = habits.require(user, id)
        Habit.checkAppearance(cmd.icon, cmd.color)
        val negative = cmd.kind == HabitKind.NEGATIVE
        val today = user.today(clock)
        // Compara com a meta vigente hoje (não com goal.target), para que uma passagem por NEGATIVE,
        // que zera a meta para SINGLE, não deixe o histórico apontando para a meta antiga.
        val currentTarget = current.targetOn(today)
        var next = current.copy(
            name = cmd.name.trim(),
            icon = cmd.icon,
            color = cmd.color,
            category = cmd.category.trim(),
            kind = cmd.kind,
            schedule = cmd.schedule,
            goal = if (negative) Goal.SINGLE else cmd.goal.copy(target = currentTarget),
            checklist = cmd.checklist(current.checklist),
            version = version,
            description = cmd.description.trim(),
            allowExtra = cmd.allowExtra,
            times = cmd.times.sortedBy { it.start },
        )
        if (!negative && cmd.goal.target.compareTo(currentTarget) != 0) {
            next = next.changeTarget(cmd.goal.target, today)
        }
        return habits.update(next)
    }
}

class DeleteHabit(private val habits: HabitRepository) {
    operator fun invoke(user: User, id: HabitId) {
        if (!habits.delete(user.id, id)) throw DomainError.NotFound("habit")
    }
}

class ReorderHabits(private val habits: HabitRepository) {
    operator fun invoke(user: User, ids: List<HabitId>) = habits.reorder(user.id, ids)
}

class ListHabits(private val habits: HabitRepository) {
    operator fun invoke(user: User): List<Habit> = habits.list(user.id)
}
