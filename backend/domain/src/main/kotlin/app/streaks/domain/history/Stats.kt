package app.streaks.domain.history

import app.streaks.domain.habit.GoalMode
import app.streaks.domain.habit.HabitKind
import app.streaks.domain.habit.isDoneEntry
import app.streaks.domain.habit.targetOn
import java.math.BigDecimal
import java.math.MathContext
import java.time.LocalDate
import kotlin.math.pow
import kotlin.math.roundToInt

data class Totals(val doneDays: Int, val dueDays: Int, val amount: BigDecimal, val rate: Double)

data class HabitStats(
    val currentStreak: Int,
    val longestStreak: Int,
    val strength: Int,
    val totalDoneDays: Int,
    val totalAmount: BigDecimal,
    val last30: Totals,
    val startedAt: LocalDate,
)

private const val STRENGTH_WINDOW = 90L
private const val HALF_LIFE_DAYS = 12.0

/**
 * Dia que entra nas contas de força e taxa.
 * - Hoje sem registro e ainda não cumprido fica de fora (como na sequência).
 * - Em "X vezes por período", os dias do período atual ainda não cumprido ficam de fora.
 * - Dia devido coberto (feito adiantado ou período cumprido) conta como cumprido.
 */
private fun HabitHistory.counts(day: LocalDate): Boolean {
    if (day.isBefore(startedAt) || day.isAfter(today) || isNeutral(day)) return false
    if (habit.kind == HabitKind.NEGATIVE) return true
    if (day == today && entryOn(day) == null && !satisfiedOn(day)) return false
    if (periodTimes() != null) return satisfiedOn(day) || periodOf(day) != periodOf(today)
    return countsAsDue(day)
}

/** Quanto o dia valeu, de 0 a 1. */
private fun HabitHistory.dayValue(day: LocalDate): Double {
    if (habit.kind == HabitKind.NEGATIVE) return if (isCompletedOn(day)) 1.0 else 0.0
    if (isCoveredOn(day)) return 1.0
    val entry = entryOn(day) ?: return 0.0
    habit.checklist?.let { return minOf(entry.steps.count { id -> it.steps.any { s -> s.id == id } }.toDouble() / it.needed, 1.0) }
    if (habit.goal.mode == GoalMode.AT_MOST) return if (habit.isDoneEntry(entry)) 1.0 else 0.0
    val target = habit.targetOn(day)
    if (target.signum() == 0) return if (entry.value.signum() > 0) 1.0 else 0.0
    return minOf(entry.value.divide(target, MathContext.DECIMAL64).toDouble(), 1.0)
}

fun HabitHistory.strength(): Int {
    var score = 0.0
    var norm = 0.0
    for (i in 0 until STRENGTH_WINDOW) {
        val day = today.minusDays(i)
        if (day.isBefore(startedAt)) break
        if (!counts(day)) continue
        val weight = 0.5.pow(i / HALF_LIFE_DAYS)
        norm += weight
        score += weight * dayValue(day)
    }
    return if (norm == 0.0) 0 else (100 * score / norm).roundToInt().coerceIn(0, 100)
}

fun HabitHistory.totals(from: LocalDate, to: LocalDate): Totals {
    var due = 0
    var doneCount = 0
    var amount = BigDecimal.ZERO
    var day = from
    while (!day.isAfter(to)) {
        if (counts(day)) {
            due++
            if (satisfiedOn(day)) doneCount++
        }
        if (habit.kind == HabitKind.QUANTITATIVE && !day.isAfter(today)) {
            entryOn(day)?.let { amount = amount.add(it.value) }
        }
        day = day.plusDays(1)
    }
    return Totals(doneCount, due, amount, if (due == 0) 0.0 else doneCount.toDouble() / due)
}

fun HabitHistory.stats(): HabitStats {
    val all = totals(startedAt, today)
    return HabitStats(
        currentStreak = currentStreak(),
        longestStreak = longestStreak(),
        strength = strength(),
        totalDoneDays = all.doneDays,
        totalAmount = all.amount,
        last30 = totals(today.minusDays(29), today),
        startedAt = startedAt,
    )
}
