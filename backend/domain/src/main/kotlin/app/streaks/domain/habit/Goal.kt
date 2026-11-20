package app.streaks.domain.habit

import app.streaks.domain.shared.ErrorCode
import app.streaks.domain.shared.check
import java.math.BigDecimal
import java.time.LocalDate

enum class GoalMode { REACH, ANY_AMOUNT, AT_MOST }

data class Goal(val target: BigDecimal, val unit: String, val increment: BigDecimal, val mode: GoalMode) {
    init {
        if (mode == GoalMode.ANY_AMOUNT) {
            check(target.signum() >= 0, "goal.target", ErrorCode.GOAL_TARGET_NEGATIVE) { "target must be >= 0" }
        } else {
            check(target.signum() > 0, "goal.target", ErrorCode.GOAL_TARGET_POSITIVE) { "target must be > 0" }
        }
        check(increment.signum() > 0, "goal.increment", ErrorCode.GOAL_INCREMENT_POSITIVE) { "increment must be > 0" }
        check(target.isStorableAmount(), "goal.target", ErrorCode.AMOUNT_FORMAT) { AMOUNT_RULE }
        check(increment.isStorableAmount(), "goal.increment", ErrorCode.AMOUNT_FORMAT) { AMOUNT_RULE }
        check(unit.length <= 20, "goal.unit", ErrorCode.GOAL_UNIT_LENGTH) { "unit too long" }
    }

    companion object {
        val SINGLE = Goal(BigDecimal.ONE, "", BigDecimal.ONE, GoalMode.REACH)
    }
}

data class GoalChange(val validFrom: LocalDate, val target: BigDecimal, val previousTarget: BigDecimal)

private const val AMOUNT_RULE = "at most 3 decimal places and below 1,000,000,000"

private val MAX_AMOUNT = BigDecimal("1000000000")

/** Cabe em numeric(12,3): até 3 casas decimais e menor que um bilhão. */
fun BigDecimal.isStorableAmount(): Boolean = stripTrailingZeros().scale() <= 3 && abs() < MAX_AMOUNT
