package app.streaks.domain.history

import app.streaks.domain.entry.Entry
import app.streaks.domain.habit.HabitKind
import app.streaks.domain.habit.Schedule
import app.streaks.domain.habit.ScheduleUnit
import app.streaks.domain.habit.TODAY
import app.streaks.domain.habit.checklist
import app.streaks.domain.habit.d
import app.streaks.domain.habit.done
import app.streaks.domain.habit.habit
import app.streaks.domain.habit.history
import app.streaks.domain.habit.isScheduledOn
import app.streaks.domain.habit.n
import app.streaks.domain.habit.quantity
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.WEDNESDAY
import kotlin.test.Test
import kotlin.test.assertEquals

class DueOnTest {
    private fun HabitHistory.due(iso: String) = isDueOn(d(iso))

    @Test
    fun `diario e devido no passado e no futuro`() {
        val h = history(habit())
        assertEquals(true, h.due("2026-11-17"))
        assertEquals(true, h.due("2026-11-23"))
    }

    @Test
    fun `dias da semana seguem o calendario`() {
        val h = history(habit(schedule = Schedule.Weekdays(setOf(MONDAY, WEDNESDAY))))
        assertEquals(true, h.due("2026-11-18"))
        assertEquals(false, h.due("2026-11-17"))
        assertEquals(true, h.due("2026-11-23"))
    }

    @Test
    fun `semanal com cota cumprida antes do dia nao e devido`() {
        val h = history(habit(schedule = Schedule.TimesPerWeek(2)), done("2026-11-16", "2026-11-17"))
        assertEquals(true, h.due("2026-11-16"))
        assertEquals(true, h.due("2026-11-17"))
        assertEquals(false, h.due("2026-11-18"))
        assertEquals(false, h.due("2026-11-19"))
        assertEquals(false, h.due("2026-11-20"))
        assertEquals(true, h.due("2026-11-23"))
    }

    @Test
    fun `semanal com cota aberta e devido ate o fim da semana`() {
        val h = history(habit(schedule = Schedule.TimesPerWeek(2)), done("2026-11-16"))
        assertEquals(true, h.due("2026-11-18"))
        assertEquals(true, h.due("2026-11-20"))
    }

    @Test
    fun `a cada 3 dias a partir da ultima vez projeta o proximo`() {
        val schedule = Schedule.EveryN(3, ScheduleUnit.DAYS, start = d("2026-11-01"), fromLastDone = true)
        val h = history(habit(schedule = schedule), done("2026-11-16"))
        assertEquals(false, h.due("2026-11-18"))
        assertEquals(true, h.due("2026-11-19"))
        generateSequence(TODAY.plusDays(1)) { it.plusDays(1) }.take(10).forEach { day ->
            assertEquals(schedule.isScheduledOn(day, h::lastDoneBefore), h.isDueOn(day), "dia $day")
        }
    }

    @Test
    fun `antes do inicio nunca e devido`() {
        val h = history(habit(createdOn = d("2026-11-18")))
        assertEquals(false, h.due("2026-11-17"))
        assertEquals(true, h.due("2026-11-18"))
    }

    @Test
    fun `isDueOn de hoje e igual ao isDueToday antigo`() {
        val schedules = listOf(
            Schedule.Daily,
            Schedule.TimesPerWeek(1),
            Schedule.TimesPerWeek(2),
            Schedule.TimesPerMonth(3),
            Schedule.Weekdays(setOf(MONDAY)),
            Schedule.Weekdays(setOf(THURSDAY)),
            Schedule.EveryN(3, ScheduleUnit.DAYS, start = d("2026-11-01")),
            Schedule.EveryN(3, ScheduleUnit.DAYS, start = d("2026-11-01"), fromLastDone = true),
            Schedule.EveryN(2, ScheduleUnit.WEEKS, start = d("2026-11-05")),
            Schedule.EveryN(1, ScheduleUnit.MONTHS, start = d("2026-10-19")),
            Schedule.EveryN(1, ScheduleUnit.MONTHS, start = d("2026-10-15"), monthWeekday = true),
        )
        val habits = schedules.flatMap { s ->
            listOf(
                habit(schedule = s),
                habit(kind = HabitKind.NEGATIVE, schedule = s),
                habit(kind = HabitKind.QUANTITATIVE, schedule = s, goal = quantity("3")),
                habit(schedule = s, checklist = checklist(2)),
            )
        }
        val entrySets = listOf(
            emptyList(),
            done("2026-11-16"),
            done("2026-11-16", "2026-11-17"),
            done("2026-11-19"),
            done("2026-11-16", "2026-11-19"),
            listOf(Entry(TODAY, n("1"))),
        )
        habits.forEach { habit ->
            entrySets.forEach { entries ->
                val h = history(habit, entries)
                assertEquals(oldIsDueToday(h), h.isDueOn(TODAY), "${habit.kind} ${habit.schedule} $entries")
                assertEquals(h.isDueOn(TODAY), h.isDueToday())
            }
        }
    }

    /** A regra do `isDueToday` antes do `isDueOn`, copiada como referência. */
    private fun oldIsDueToday(h: HabitHistory): Boolean {
        if (h.isNeutral(h.today)) return false
        if (h.habit.kind == HabitKind.NEGATIVE) return true
        h.periodTimes()?.let { return h.doneInPeriod(h.today) < it || h.entryOn(h.today) != null }
        return h.isScheduled(h.today)
    }
}
