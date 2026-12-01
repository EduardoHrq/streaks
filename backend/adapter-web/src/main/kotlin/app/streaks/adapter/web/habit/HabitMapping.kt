package app.streaks.adapter.web.habit

import app.streaks.adapter.web.common.enumOf
import app.streaks.adapter.web.common.parseTime
import app.streaks.adapter.web.entry.toDto
import app.streaks.adapter.web.today.toDto
import app.streaks.adapter.web.user.toDto
import app.streaks.application.habit.HabitCommand
import app.streaks.application.habit.StepInput
import app.streaks.domain.habit.Goal
import app.streaks.domain.habit.GoalMode
import app.streaks.domain.habit.Habit
import app.streaks.domain.habit.HabitKind
import app.streaks.domain.habit.Schedule
import app.streaks.domain.habit.ScheduleUnit
import app.streaks.domain.habit.TimeSlot
import app.streaks.domain.shared.DomainError
import app.streaks.domain.shared.ErrorCode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.UUID

fun ScheduleDto.toDomain(): Schedule {
    fun <T> req(name: String, v: T?): T = v ?: throw DomainError.Invalid("schedule.$name", ErrorCode.REQUEST_REQUIRED, "$name is required")
    return when (type) {
        "DAILY" -> Schedule.Daily
        "TIMES_PER_WEEK" -> Schedule.TimesPerWeek(req("times", times))
        "TIMES_PER_MONTH" -> Schedule.TimesPerMonth(req("times", times))
        "WEEKDAYS" -> Schedule.Weekdays(req("weekdays", weekdays).toSet())
        "EVERY_N" -> Schedule.EveryN(
            every = req("every", every),
            unit = enumOf<ScheduleUnit>("schedule.unit", req("unit", unit)),
            start = req("start", start),
            fromLastDone = fromLastDone ?: false,
            monthWeekday = monthWeekday ?: false,
        )
        else -> throw DomainError.Invalid("schedule.type", ErrorCode.REQUEST_UNKNOWN_VALUE, "unknown type '$type'")
    }
}

fun Schedule.toDto(): ScheduleDto = when (this) {
    Schedule.Daily -> ScheduleDto("DAILY")
    is Schedule.TimesPerWeek -> ScheduleDto("TIMES_PER_WEEK", times = times)
    is Schedule.TimesPerMonth -> ScheduleDto("TIMES_PER_MONTH", times = times)
    is Schedule.Weekdays -> ScheduleDto("WEEKDAYS", weekdays = days.sorted())
    is Schedule.EveryN -> ScheduleDto(
        "EVERY_N", every = every, unit = unit.name, start = start,
        fromLastDone = fromLastDone, monthWeekday = monthWeekday,
    )
}

fun HabitRequest.toCommand(): HabitCommand {
    val kind = enumOf<HabitKind>("kind", kind)
    val goal = goal?.let { Goal(it.target, it.unit, it.increment, enumOf<GoalMode>("goal.mode", it.mode)) } ?: Goal.SINGLE
    return HabitCommand(
        name = name,
        icon = icon,
        color = color,
        category = category,
        kind = kind,
        schedule = schedule.toDomain(),
        goal = goal,
        checklistSteps = checklist?.steps?.mapIndexed { i, s -> StepInput(s.id, s.title, s.time?.toDomain("checklist.steps[$i].time.start")) },
        checklistRequired = checklist?.required,
        description = description,
        allowExtra = allowExtra,
        times = times.mapIndexed { i, t -> t.toDomain("times[$i].start") },
    )
}

fun Habit.toDto() = HabitDto(
    id = id.value.toString(),
    name = name,
    icon = icon,
    color = color,
    category = category,
    kind = kind.name,
    schedule = schedule.toDto(),
    goal = GoalDto(goal.target, goal.unit, goal.increment, goal.mode.name),
    checklist = checklist?.let { c -> ChecklistDto(c.steps.map { StepDto(it.id.value, it.title, it.time?.toDto()) }, c.required) },
    sortOrder = sortOrder,
    version = version,
    archived = archivedAt != null,
    description = description,
    allowExtra = allowExtra,
    times = times.map { it.toDto() },
)

internal val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm")

private fun TimeSlotDto.toDomain(startField: String): TimeSlot = TimeSlot(parseTime(startField, start), durationMinutes)

private fun TimeSlot.toDto() = TimeSlotDto(start.format(TIME_FORMAT), durationMinutes)
