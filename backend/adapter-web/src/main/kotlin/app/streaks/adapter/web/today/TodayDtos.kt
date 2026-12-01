package app.streaks.adapter.web.today

import app.streaks.adapter.web.habit.HabitDto
import app.streaks.domain.habit.canIncrement
import app.streaks.domain.history.currentStreak
import app.streaks.domain.history.longestStreak
import app.streaks.domain.history.strength
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDate
import org.eclipse.microprofile.openapi.annotations.media.Schema

data class DayCellDto(
    val date: LocalDate,
    @field:Schema(enumeration = ["DONE", "PARTIAL", "MISSED", "TODAY_PENDING", "OFF", "COVERED", "RELAPSE", "BEFORE_START", "FUTURE"])
    val state: String,
    val laps: Int?,
    val fraction: Double?,
    val value: BigDecimal?,
    val checkedSteps: List<String>,
)

data class TodayItemDto(
    val habit: HabitDto,
    val cell: DayCellDto,
    val due: Boolean,
    val currentStreak: Int,
    val week: List<DayCellDto>,
    val canIncrement: Boolean,
)

data class AgendaRowDto(
    val habitId: String,
    val stepId: String?,
    val start: String?,
    val durationMinutes: Int?,
    val end: String?,
    val stepDone: Boolean?,
)

data class AgendaSectionDto(
    @field:Schema(enumeration = ["ANYTIME", "TIMED", "OFF_DAY"])
    val kind: String,
    val start: String?,
    val rows: List<AgendaRowDto>,
)

data class DayProgressDto(val date: LocalDate, val progress: Double?)

data class WeekSummaryDto(val days: List<DayProgressDto>, val progress: Double?)

data class TodayDto(
    val date: LocalDate,
    val items: List<TodayItemDto>,
    val sections: List<AgendaSectionDto>,
    val weekSummary: WeekSummaryDto,
)

data class TotalsDto(val doneDays: Int, val dueDays: Int, val amount: BigDecimal, val rate: Double)

data class StatsDto(
    val currentStreak: Int,
    val longestStreak: Int,
    val strength: Int,
    val totalDoneDays: Int,
    val totalAmount: BigDecimal,
    val last30: TotalsDto,
    val startedAt: LocalDate,
)
