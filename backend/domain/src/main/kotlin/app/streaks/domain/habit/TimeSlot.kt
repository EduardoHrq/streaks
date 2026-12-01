package app.streaks.domain.habit

import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** Horário de um hábito ou etapa: início `HH:mm` e duração opcional; o fim pode passar da meia-noite. */
@ConsistentCopyVisibility
data class TimeSlot private constructor(val start: LocalTime, val durationMinutes: Int?) {
    val end: LocalTime? get() = durationMinutes?.let { start.plusMinutes(it.toLong()) }

    companion object {
        const val MAX_DURATION_MINUTES = 1440

        operator fun invoke(start: LocalTime, durationMinutes: Int? = null): TimeSlot =
            TimeSlot(start.truncatedTo(ChronoUnit.MINUTES), durationMinutes)

        fun isValidDuration(durationMinutes: Int?): Boolean = durationMinutes == null || durationMinutes in 1..MAX_DURATION_MINUTES
    }
}
