package app.streaks.application.entry

import app.streaks.application.habit.HabitRepository
import app.streaks.application.shared.dayView
import app.streaks.application.shared.require
import app.streaks.application.shared.requireNotFuture
import app.streaks.domain.entry.Entry
import app.streaks.domain.habit.capOn
import app.streaks.domain.habit.isStorableAmount
import app.streaks.domain.shared.DomainError
import app.streaks.domain.shared.ErrorCode
import app.streaks.domain.shared.HabitId
import app.streaks.domain.shared.SubstepId
import app.streaks.domain.user.User
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate

class SetEntry(private val habits: HabitRepository, private val entries: EntryRepository, private val clock: Clock) {
    operator fun invoke(user: User, id: HabitId, day: LocalDate, value: BigDecimal, steps: Set<SubstepId>): DayView {
        val habit = habits.require(user, id)
        requireNotFuture(day, user, clock)
        if (value.signum() < 0 || !value.isStorableAmount()) {
            throw DomainError.Invalid("value", ErrorCode.ENTRY_VALUE_INVALID, "must be >= 0, at most 3 decimal places and below 1,000,000,000")
        }
        val known = habit.checklist?.steps?.map { it.id }?.toSet().orEmpty()
        if (!known.containsAll(steps)) throw DomainError.Invalid("steps", ErrorCode.ENTRY_STEPS_UNKNOWN, "unknown step")
        habit.capOn(day)?.let { cap ->
            // Acima do teto só é recusado quando sobe o valor: baixar continua valendo (ex.: depois de reduzir a meta).
            val current = entries.list(user.id, habit.id, day, day).firstOrNull()?.value ?: BigDecimal.ZERO
            if (value > cap && value > current) {
                throw DomainError.Invalid("value", ErrorCode.ENTRY_LIMIT_REACHED, "above the goal or limit")
            }
        }
        if (value.signum() == 0 && steps.isEmpty()) {
            entries.delete(user.id, habit.id, day)
        } else {
            entries.put(user.id, habit.id, Entry(day, value, steps))
        }
        return entries.dayView(habit, day, user, clock)
    }
}

class IncrementEntry(
    private val habits: HabitRepository,
    private val entries: EntryRepository,
    private val idempotency: IdempotencyStore,
    private val clock: Clock,
) {
    operator fun invoke(user: User, id: HabitId, day: LocalDate, idempotencyKey: String): DayView {
        val habit = habits.require(user, id)
        requireNotFuture(day, user, clock)
        if (idempotencyKey.isBlank() || idempotencyKey.length > 100) {
            throw DomainError.Invalid("idempotencyKey", ErrorCode.ENTRY_IDEMPOTENCY_KEY_LENGTH, "must be 1..100 chars")
        }
        return idempotency.once(
            user.id,
            idempotencyKey,
            action = {
                val cap = habit.capOn(day)
                val current = entries.list(user.id, habit.id, day, day).firstOrNull()?.value ?: BigDecimal.ZERO
                if (cap != null && current >= cap) {
                    throw DomainError.Invalid("value", ErrorCode.ENTRY_LIMIT_REACHED, "goal or limit already reached")
                }
                entries.increment(user.id, habit.id, day, habit.goal.increment, cap)
                entries.dayView(habit, day, user, clock)
            },
            replay = { entries.dayView(habit, day, user, clock) },
        )
    }
}

class DeleteEntry(private val habits: HabitRepository, private val entries: EntryRepository, private val clock: Clock) {
    operator fun invoke(user: User, id: HabitId, day: LocalDate): DayView {
        val habit = habits.require(user, id)
        entries.delete(user.id, habit.id, day)
        return entries.dayView(habit, day, user, clock)
    }
}
