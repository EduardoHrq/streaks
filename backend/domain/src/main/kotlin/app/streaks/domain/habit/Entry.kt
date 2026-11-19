package app.streaks.domain.habit

import java.math.BigDecimal
import java.time.LocalDate

data class Entry(val day: LocalDate, val value: BigDecimal, val steps: Set<SubstepId> = emptySet())
