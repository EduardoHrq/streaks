package app.streaks.domain.history

import java.time.LocalDate

/** Dias que não contam nem a favor nem contra (férias, descanso). Ponto de extensão da v2. */
fun interface NeutralDayPolicy {
    fun isNeutral(day: LocalDate): Boolean

    companion object {
        val NONE = NeutralDayPolicy { false }
    }
}
