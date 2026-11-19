package app.streaks.domain.habit

import java.math.BigDecimal
import java.time.LocalDate

enum class GoalMode { REACH, ANY_AMOUNT, AT_MOST }

data class Goal(val target: BigDecimal, val unit: String, val increment: BigDecimal, val mode: GoalMode) {
    init {
        if (mode == GoalMode.ANY_AMOUNT) {
            check(target.signum() >= 0, "goal") { "target must be >= 0" }
        } else {
            check(target.signum() > 0, "goal") { "target must be > 0" }
        }
        check(increment.signum() > 0, "goal") { "increment must be > 0" }
        check(target.isStorableAmount() && increment.isStorableAmount(), "goal") {
            "at most 3 decimal places and below 1,000,000,000"
        }
        check(unit.length <= 20, "goal") { "unit too long" }
    }

    companion object {
        val SINGLE = Goal(BigDecimal.ONE, "", BigDecimal.ONE, GoalMode.REACH)
    }
}

data class GoalChange(val validFrom: LocalDate, val target: BigDecimal, val previousTarget: BigDecimal)

private val MAX_AMOUNT = BigDecimal("1000000000")

/** Cabe em numeric(12,3): até 3 casas decimais e menor que um bilhão. */
fun BigDecimal.isStorableAmount(): Boolean = stripTrailingZeros().scale() <= 3 && abs() < MAX_AMOUNT
