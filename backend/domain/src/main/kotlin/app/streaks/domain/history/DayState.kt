package app.streaks.domain.history

import app.streaks.domain.entry.Progress
import app.streaks.domain.shared.SubstepId
import java.math.BigDecimal
import java.time.LocalDate

enum class DayState { DONE, PARTIAL, MISSED, TODAY_PENDING, OFF, COVERED, RELAPSE, BEFORE_START, FUTURE }

data class DayCell(
    val date: LocalDate,
    val state: DayState,
    val progress: Progress?,
    val value: BigDecimal?,
    val steps: Set<SubstepId> = emptySet(),
)
