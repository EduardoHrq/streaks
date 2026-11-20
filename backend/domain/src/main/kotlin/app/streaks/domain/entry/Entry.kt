package app.streaks.domain.entry

import app.streaks.domain.shared.SubstepId
import java.math.BigDecimal
import java.time.LocalDate

data class Entry(val day: LocalDate, val value: BigDecimal, val steps: Set<SubstepId> = emptySet())
