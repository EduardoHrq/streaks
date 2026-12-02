package app.streaks.domain.habit

import app.streaks.domain.entry.Entry
import app.streaks.domain.history.HabitHistory
import app.streaks.domain.shared.HabitId
import app.streaks.domain.shared.SubstepId
import app.streaks.domain.shared.UserId
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

fun d(iso: String): LocalDate = LocalDate.parse(iso)
fun n(v: String): BigDecimal = BigDecimal(v)

val TODAY: LocalDate = d("2026-11-19")
val USER = UserId(UUID.fromString("00000000-0000-0000-0000-000000000001"))

fun habit(
    kind: HabitKind = HabitKind.POSITIVE,
    schedule: Schedule = Schedule.Daily,
    goal: Goal = Goal.SINGLE,
    checklist: Checklist? = null,
    createdOn: LocalDate = d("2026-11-01"),
    name: String = "Beber água",
    description: String = "",
    allowExtra: Boolean = false,
    times: List<TimeSlot> = emptyList(),
    icon: String = "drop",
    color: String = "#3b82f6",
): Habit = Habit.create(
    id = HabitId(UUID.randomUUID()),
    userId = USER,
    name = name,
    icon = icon,
    color = color,
    category = "",
    kind = kind,
    schedule = schedule,
    goal = goal,
    checklist = checklist,
    sortOrder = 0,
    createdOn = createdOn,
    description = description,
    allowExtra = allowExtra,
    times = times,
)

fun quantity(target: String, mode: GoalMode = GoalMode.REACH, increment: String = "1") =
    Goal(n(target), "un", n(increment), mode)

fun checklist(size: Int, required: Int? = null) =
    Checklist((1..size).map { Substep(SubstepId("s$it"), "Etapa $it") }, required)

fun done(vararg days: String): List<Entry> = days.map { Entry(d(it), java.math.BigDecimal.ONE) }

fun history(habit: Habit, entries: List<Entry> = emptyList(), today: LocalDate = TODAY) =
    HabitHistory(habit, entries, java.time.DayOfWeek.MONDAY, today)
