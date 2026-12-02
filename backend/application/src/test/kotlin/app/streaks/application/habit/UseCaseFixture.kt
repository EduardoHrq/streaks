package app.streaks.application.habit

import app.streaks.application.entry.DeleteEntry
import app.streaks.application.entry.IncrementEntry
import app.streaks.application.entry.SetEntry
import app.streaks.application.fakes.InMemoryEntryRepository
import app.streaks.application.fakes.InMemoryHabitRepository
import app.streaks.application.fakes.InMemoryIdempotencyStore
import app.streaks.application.shared.historyOf
import app.streaks.application.today.GetHabitHistory
import app.streaks.application.today.GetHabitStats
import app.streaks.application.today.GetToday
import app.streaks.domain.habit.Goal
import app.streaks.domain.habit.GoalMode
import app.streaks.domain.habit.HabitKind
import app.streaks.domain.habit.Schedule
import app.streaks.domain.habit.TimeSlot
import app.streaks.domain.shared.UserId
import app.streaks.domain.user.User
import java.math.BigDecimal
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID

fun d(iso: String): LocalDate = LocalDate.parse(iso)
fun n(v: String) = BigDecimal(v)

/** 02:00 UTC de 20/11 = 23:00 de 19/11 em São Paulo. */
val CLOCK: Clock = Clock.fixed(Instant.parse("2026-11-20T02:00:00Z"), ZoneOffset.UTC)

fun user(id: Int = 1) = User(
    UserId(UUID.fromString("00000000-0000-0000-0000-00000000000$id")),
    "u$id@streaks.local", "plain:x", ZoneId.of("America/Sao_Paulo"), DayOfWeek.MONDAY,
)

fun command(
    name: String = "Água",
    kind: HabitKind = HabitKind.POSITIVE,
    schedule: Schedule = Schedule.Daily,
    goal: Goal = Goal.SINGLE,
    checklistTitles: List<String>? = null,
    description: String = "",
    allowExtra: Boolean = false,
    checklistSteps: List<StepInput>? = checklistTitles?.map { StepInput(null, it) },
    times: List<TimeSlot> = emptyList(),
    icon: String = "drop",
    color: String = "#3b82f6",
) = HabitCommand(name, icon, color, "", kind, schedule, goal, checklistSteps, null, description, allowExtra, times)

fun quantity(target: String, increment: String = "1") = Goal(n(target), "ml", n(increment), GoalMode.REACH)

class UseCases {
    val habits = InMemoryHabitRepository()
    val entries = InMemoryEntryRepository(habits)
    val idempotency = InMemoryIdempotencyStore()
    val create = CreateHabit(habits, CLOCK)
    val update = UpdateHabit(habits, CLOCK)
    val delete = DeleteHabit(habits)
    val reorder = ReorderHabits(habits)
    val list = ListHabits(habits)
    val setEntry = SetEntry(habits, entries, CLOCK)
    val increment = IncrementEntry(habits, entries, idempotency, CLOCK)
    val deleteEntry = DeleteEntry(habits, entries, CLOCK)
    val today = GetToday(habits, entries, CLOCK)
    val historyOf = GetHabitHistory(habits, entries, CLOCK)
    val statsOf = GetHabitStats(habits, entries, CLOCK)
}
