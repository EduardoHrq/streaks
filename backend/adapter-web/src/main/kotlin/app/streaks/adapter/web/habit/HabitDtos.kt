package app.streaks.adapter.web.habit

import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDate
import org.eclipse.microprofile.openapi.annotations.media.Schema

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

data class TimeSlotDto(val start: String, val durationMinutes: Int? = null)

data class StepDto(val id: String, val title: String, val time: TimeSlotDto? = null)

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
    val times: List<TimeSlotDto>,
)

data class StepRequest(val id: String? = null, val title: String, val time: TimeSlotDto? = null)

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
    val times: List<TimeSlotDto> = emptyList(),
)

data class ReorderRequest(val ids: List<String>)
