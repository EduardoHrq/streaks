package app.streaks.application.habit

import app.streaks.application.port.HabitRepository
import app.streaks.domain.habit.Habit
import app.streaks.domain.habit.HabitId
import app.streaks.domain.habit.HabitKind
import app.streaks.domain.habit.Goal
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
        )
        habits.insert(habit)
        return habit
    }
}

class UpdateHabit(private val habits: HabitRepository, private val clock: Clock) {
    operator fun invoke(user: User, id: HabitId, version: Long, cmd: HabitCommand): Habit {
        val current = habits.require(user, id)
        val negative = cmd.kind == HabitKind.NEGATIVE
        val goal = if (negative) Goal.SINGLE else cmd.goal
        var next = current.copy(
            name = cmd.name.trim(),
            icon = cmd.icon,
            color = cmd.color,
            category = cmd.category.trim(),
            kind = cmd.kind,
            schedule = cmd.schedule,
            goal = if (negative) Goal.SINGLE else goal.copy(target = current.goal.target),
            checklist = cmd.checklist(current.checklist),
            version = version,
        )
        if (!negative && goal.target.compareTo(current.goal.target) != 0) {
            next = next.changeTarget(goal.target, user.today(clock))
        }
        return habits.update(next)
    }
}

class DeleteHabit(private val habits: HabitRepository) {
    operator fun invoke(user: User, id: HabitId) {
        if (!habits.delete(user.id, id)) throw app.streaks.domain.habit.DomainError.NotFound("habit")
    }
}

class ReorderHabits(private val habits: HabitRepository) {
    operator fun invoke(user: User, ids: List<HabitId>) = habits.reorder(user.id, ids)
}

class ListHabits(private val habits: HabitRepository) {
    operator fun invoke(user: User): List<Habit> = habits.list(user.id)
}
