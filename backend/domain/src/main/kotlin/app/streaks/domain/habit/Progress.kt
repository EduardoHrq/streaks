package app.streaks.domain.habit

import java.math.BigDecimal
import java.math.MathContext

/** [laps]: quantas vezes a meta foi batida; [fraction]: parte da volta atual (0..1). */
data class Progress(val laps: Int, val fraction: Double) {
    val reachedGoal: Boolean get() = laps > 0

    companion object {
        val NONE = Progress(0, 0.0)
        val DONE = Progress(1, 0.0)

        fun of(value: BigDecimal, target: BigDecimal): Progress {
            if (target.signum() <= 0 || value.signum() <= 0) return NONE
            val ratio = value.divide(target, MathContext.DECIMAL64)
            val laps = ratio.toInt()
            val rest = if (laps == 0) ratio else value.remainder(target).divide(target, MathContext.DECIMAL64)
            return Progress(laps, rest.toDouble())
        }
    }
}
