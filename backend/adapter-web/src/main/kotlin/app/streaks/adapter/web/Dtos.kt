package app.streaks.adapter.web

import org.eclipse.microprofile.openapi.annotations.media.Schema
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDate

data class ScheduleDto(
    @field:Schema(enumeration = ["DAILY", "TIMES_PER_WEEK", "TIMES_PER_MONTH", "WEEKDAYS", "EVERY_N"])
    val type: String,
    val times: Int? = null,
    val weekdays: List<DayOfWeek>? = null,
    val every: Int? = null,
    @field:Schema(enumeration = ["DAYS", "WEEKS", "MONTHS"])
    val unit: String? = null,
    val start: LocalDate? = null,
    val fromLastDone: Boolean? = null,
    val monthWeekday: Boolean? = null,
)

data class GoalDto(val target: BigDecimal, val unit: String = "", val increment: BigDecimal = BigDecimal.ONE,
    @field:Schema(enumeration = ["REACH", "ANY_AMOUNT", "AT_MOST"]) val mode: String = "REACH",
)

data class StepDto(val id: String, val title: String)

data class ChecklistDto(val steps: List<StepDto>, val required: Int?)

data class HabitDto(
    val id: String,
    val name: String,
    val icon: String,
    val color: String,
    val category: String,
    @field:Schema(enumeration = ["POSITIVE", "NEGATIVE", "QUANTITATIVE"])
    val kind: String,
    val schedule: ScheduleDto,
    val goal: GoalDto,
    val checklist: ChecklistDto?,
    val sortOrder: Int,
    val version: Long,
    val archived: Boolean,
    val description: String,
    val allowExtra: Boolean,
)

data class StepRequest(val id: String? = null, val title: String)

data class ChecklistRequest(val steps: List<StepRequest>, val required: Int? = null)

data class HabitRequest(
    val name: String,
    val icon: String = "target",
    val color: String = "#64748b",
    val category: String = "",
    @field:Schema(enumeration = ["POSITIVE", "NEGATIVE", "QUANTITATIVE"])
    val kind: String,
    val schedule: ScheduleDto,
    val goal: GoalDto? = null,
    val checklist: ChecklistRequest? = null,
    val version: Long? = null,
    val description: String = "",
    val allowExtra: Boolean = false,
)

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

data class TodayDto(val date: LocalDate, val items: List<TodayItemDto>)

data class DayViewDto(val habitId: String, val cell: DayCellDto, val currentStreak: Int, val canIncrement: Boolean)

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

data class EntryRequest(val value: BigDecimal = BigDecimal.ZERO, val steps: List<String> = emptyList())

data class LoginRequest(val email: String, val password: String)

data class MeDto(val id: String, val email: String, val timezone: String, val weekStart: DayOfWeek)

data class SettingsRequest(val timezone: String? = null, val weekStart: DayOfWeek? = null)

data class ReorderRequest(val ids: List<String>)

data class ErrorDto(val error: String, val code: String, val field: String? = null, val message: String)

data class WhoAmIDto(val pod: String, val version: String)
