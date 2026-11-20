package app.streaks.adapter.web

import app.streaks.application.habit.DayView
import app.streaks.application.habit.HabitCommand
import app.streaks.application.habit.StepInput
import app.streaks.application.habit.TodayView
import app.streaks.domain.habit.DayCell
import app.streaks.domain.habit.DomainError
import app.streaks.domain.habit.ErrorCode
import app.streaks.domain.habit.Goal
import app.streaks.domain.habit.GoalMode
import app.streaks.domain.habit.Habit
import app.streaks.domain.habit.HabitId
import app.streaks.domain.habit.HabitKind
import app.streaks.domain.habit.HabitStats
import app.streaks.domain.habit.Schedule
import app.streaks.domain.habit.ScheduleUnit
import app.streaks.domain.habit.Totals
import app.streaks.domain.user.User
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.UUID

internal inline fun <reified E : Enum<E>> enumOf(field: String, value: String?): E =
    enumValues<E>().firstOrNull { it.name == value } ?: throw DomainError.Invalid(field, ErrorCode.REQUEST_UNKNOWN_VALUE, "unknown value '$value'")

internal fun parseHabitId(raw: String): HabitId =
    try { HabitId(UUID.fromString(raw)) } catch (e: IllegalArgumentException) { throw DomainError.NotFound("habit") }

internal fun parseDate(field: String, raw: String?): LocalDate =
    try { LocalDate.parse(raw ?: throw DomainError.Invalid(field, ErrorCode.REQUEST_REQUIRED, "required")) }
    catch (e: DateTimeParseException) { throw DomainError.Invalid(field, ErrorCode.REQUEST_DATE_FORMAT, "expected yyyy-MM-dd") }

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
        checklistSteps = checklist?.steps?.map { StepInput(it.id, it.title) },
        checklistRequired = checklist?.required,
        description = description,
        allowExtra = allowExtra,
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
    checklist = checklist?.let { c -> ChecklistDto(c.steps.map { StepDto(it.id.value, it.title) }, c.required) },
    sortOrder = sortOrder,
    version = version,
    archived = archivedAt != null,
    description = description,
    allowExtra = allowExtra,
)

fun DayCell.toDto() = DayCellDto(date, state.name, progress?.laps, progress?.fraction, value, steps.map { it.value })

fun DayView.toDto() = DayViewDto(habitId.value.toString(), cell.toDto(), currentStreak, canIncrement)

fun TodayView.toDto() = TodayDto(
    date,
    items.map { TodayItemDto(it.habit.toDto(), it.cell.toDto(), it.due, it.currentStreak, it.week.map { c -> c.toDto() }, it.canIncrement) },
)

fun Totals.toDto() = TotalsDto(doneDays, dueDays, amount, rate)

fun HabitStats.toDto() = StatsDto(currentStreak, longestStreak, strength, totalDoneDays, totalAmount, last30.toDto(), startedAt)

fun User.toDto() = MeDto(id.value.toString(), email, timezone.id, weekStart)
