package app.streaks.domain.habit

import java.math.BigDecimal
import java.time.LocalDate

/** Meta vigente no [day], respeitando o histórico de mudanças. */
fun Habit.targetOn(day: LocalDate): BigDecimal {
    if (goalHistory.isEmpty()) return goal.target
    return goalHistory.lastOrNull { !it.validFrom.isAfter(day) }?.target
        ?: goalHistory.first().previousTarget
}

private fun Habit.checkedCount(entry: Entry): Int {
    val ids = checklist!!.steps.map { it.id }.toSet()
    return entry.steps.count { it in ids }
}

/** Se o registro completa o dia. Para NEGATIVE, um registro é recaída e nunca completa. */
fun Habit.isDoneEntry(entry: Entry): Boolean {
    if (kind == HabitKind.NEGATIVE) return false
    checklist?.let { return checkedCount(entry) >= it.needed }
    val target = targetOn(entry.day)
    val value = entry.value
    return when (goal.mode) {
        GoalMode.REACH -> value.signum() > 0 && value >= target
        GoalMode.ANY_AMOUNT -> value.signum() > 0
        GoalMode.AT_MOST -> value.signum() > 0 && value <= target
    }
}

fun Habit.progressOf(entry: Entry?): Progress {
    if (entry == null || kind == HabitKind.NEGATIVE) return Progress.NONE
    checklist?.let {
        val checked = checkedCount(entry)
        return if (checked >= it.needed) Progress.DONE else Progress(0, checked.toDouble() / it.needed)
    }
    val target = targetOn(entry.day)
    val value = entry.value
    return when (goal.mode) {
        GoalMode.REACH -> Progress.of(value, target)
        GoalMode.ANY_AMOUNT ->
            if (value.signum() > 0 && (target.signum() == 0 || value < target)) Progress.DONE
            else Progress.of(value, target)
        GoalMode.AT_MOST ->
            if (isDoneEntry(entry)) Progress.DONE
            else Progress(0, if (value.signum() > 0) 1.0 else 0.0)
    }
}
