package app.streaks.adapter.web.entry

import app.streaks.adapter.web.today.DayCellDto
import app.streaks.domain.habit.canIncrement
import app.streaks.domain.history.currentStreak
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDate
import org.eclipse.microprofile.openapi.annotations.media.Schema

data class DayViewDto(val habitId: String, val cell: DayCellDto, val currentStreak: Int, val canIncrement: Boolean)

data class EntryRequest(val value: BigDecimal = BigDecimal.ZERO, val steps: List<String> = emptyList())
