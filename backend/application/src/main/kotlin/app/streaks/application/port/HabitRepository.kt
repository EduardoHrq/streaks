package app.streaks.application.port

import app.streaks.domain.habit.Habit
import app.streaks.domain.habit.HabitId
import app.streaks.domain.habit.UserId

interface HabitRepository {
    fun find(user: UserId, id: HabitId): Habit?
    fun list(user: UserId, includeArchived: Boolean = false): List<Habit>
    fun insert(habit: Habit)

    /** Grava se `habit.version` for a versão atual; devolve com `version + 1`. Senão lança `DomainError.Conflict`. */
    fun update(habit: Habit): Habit
    fun delete(user: UserId, id: HabitId): Boolean
    fun reorder(user: UserId, ids: List<HabitId>)
}
