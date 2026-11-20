package app.streaks.domain.history

import app.streaks.domain.entry.Entry
import app.streaks.domain.habit.GoalMode
import app.streaks.domain.habit.HabitKind
import app.streaks.domain.habit.Schedule
import app.streaks.domain.habit.ScheduleUnit
import app.streaks.domain.habit.TODAY
import app.streaks.domain.habit.d
import app.streaks.domain.habit.done
import app.streaks.domain.habit.habit
import app.streaks.domain.habit.history
import app.streaks.domain.habit.n
import app.streaks.domain.habit.quantity
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.WEDNESDAY
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StreaksTest {
    private fun range(from: String, to: String) =
        generateSequence(d(from)) { it.plusDays(1) }.takeWhile { !it.isAfter(d(to)) }.map { it.toString() }.toList()

    @Test
    fun `diario - hoje pendente nao quebra`() {
        assertEquals(4, history(habit(), done(*range("2026-11-15", "2026-11-18").toTypedArray())).currentStreak())
        assertEquals(5, history(habit(), done(*range("2026-11-15", "2026-11-19").toTypedArray())).currentStreak())
        assertEquals(0, history(habit(), done(*range("2026-11-15", "2026-11-17").toTypedArray())).currentStreak())
    }

    @Test
    fun `diario - recorde`() {
        val days = range("2026-11-01", "2026-11-05") + range("2026-11-15", "2026-11-18")
        assertEquals(5, history(habit(), done(*days.toTypedArray())).longestStreak())
    }

    @Test
    fun `dias da semana pulam os nao agendados`() {
        val h = habit(schedule = Schedule.Weekdays(setOf(MONDAY, WEDNESDAY, FRIDAY)))
        assertEquals(5, history(h, done("2026-11-09", "2026-11-11", "2026-11-13", "2026-11-16", "2026-11-18")).currentStreak())
        assertEquals(3, history(h, done("2026-11-09", "2026-11-13", "2026-11-16", "2026-11-18")).currentStreak())
    }

    @Test
    fun `vezes por semana conta semanas cumpridas`() {
        val h = habit(schedule = Schedule.TimesPerWeek(2), createdOn = d("2026-10-01"))
        val base = arrayOf("2026-11-02", "2026-11-04", "2026-11-09", "2026-11-10", "2026-11-16")
        assertEquals(2, history(h, done(*base)).currentStreak())
        assertEquals(3, history(h, done(*base, "2026-11-18")).currentStreak())
        assertEquals(3, history(h, done(*base, "2026-11-18")).longestStreak())
    }

    @Test
    fun `vezes por mes conta meses cumpridos`() {
        val h = habit(schedule = Schedule.TimesPerMonth(3), createdOn = d("2026-09-01"))
        val days = done("2026-10-01", "2026-10-10", "2026-10-20", "2026-11-01", "2026-11-02", "2026-11-03")
        assertEquals(2, history(h, days).currentStreak())
    }

    @Test
    fun `evitar conta dias limpos`() {
        val h = history(habit(kind = HabitKind.NEGATIVE, createdOn = d("2026-11-10")), done("2026-11-14"))
        assertEquals(5, h.currentStreak())
        assertEquals(5, h.longestStreak())
    }

    @Test
    fun `cada N dias`() {
        val h = habit(schedule = Schedule.EveryN(3, ScheduleUnit.DAYS, d("2026-11-01")))
        assertEquals(5, history(h, done("2026-11-04", "2026-11-07", "2026-11-10", "2026-11-13", "2026-11-16")).currentStreak())
    }

    @Test
    fun `a partir da ultima vez feito mais vezes que o necessario`() {
        val s = Schedule.EveryN(3, ScheduleUnit.DAYS, d("2026-11-01"), fromLastDone = true)
        val days = generateSequence(d("2026-11-01")) { it.plusDays(2) }.takeWhile { !it.isAfter(TODAY) }.map { it.toString() }.toList()
        val h = history(habit(schedule = s), done(*days.toTypedArray()))
        assertEquals(10, h.currentStreak())
        assertEquals(10, h.longestStreak())
        assertEquals(100, h.strength())
    }

    @Test
    fun `sem registros`() {
        val h = history(habit())
        assertEquals(0, h.currentStreak())
        assertEquals(0, h.longestStreak())
    }

    @Test
    fun `no maximo so soma hoje na sequencia quando o dia termina`() {
        val h = habit(kind = HabitKind.QUANTITATIVE, goal = quantity("3", GoalMode.AT_MOST), createdOn = d("2026-11-10"))
        val entries = listOf(Entry(d("2026-11-17"), n("2")), Entry(d("2026-11-18"), n("1")), Entry(TODAY, n("1")))
        assertEquals(2, history(h, entries).currentStreak())
        assertEquals(3, history(h, entries, today = TODAY.plusDays(1)).longestStreak())
    }

    private fun everyDay(from: java.time.LocalDate, to: java.time.LocalDate, skip: Set<java.time.LocalDate> = emptySet()) =
        generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.filterNot { it in skip }
            .map { Entry(it, n("1")) }.toList()

    @Test
    fun `janela com quebra dentro dela conhece a sequencia`() {
        val h = habit(createdOn = d("2025-01-01"))
        val window = d("2026-11-01")
        val entries = everyDay(window, TODAY, skip = setOf(d("2026-11-10")))
        val hist = HabitHistory(h, entries, MONDAY, TODAY, loadedFrom = window, firstEntry = d("2025-01-01"))
        assertEquals(9, hist.currentStreakOrNull())
    }

    @Test
    fun `sequencia que atravessa a janela pede o historico completo`() {
        val h = habit(createdOn = d("2025-01-01"))
        val window = d("2026-11-01")
        val hist = HabitHistory(h, everyDay(window, TODAY), MONDAY, TODAY, loadedFrom = window, firstEntry = d("2025-01-01"))
        assertNull(hist.currentStreakOrNull())
        assertEquals(19, history(h, everyDay(window, TODAY)).currentStreak())
    }

    @Test
    fun `habito que comecou dentro da janela nao precisa de mais nada`() {
        val h = habit(createdOn = d("2026-11-05"))
        val window = d("2026-11-01")
        val hist = HabitHistory(h, everyDay(d("2026-11-05"), TODAY), MONDAY, TODAY, loadedFrom = window, firstEntry = d("2026-11-05"))
        assertEquals(15, hist.currentStreakOrNull())
    }

    @Test
    fun `evitar e vezes por semana tambem avisam quando a janela nao basta`() {
        val window = d("2026-11-01")
        val avoid = habit(kind = HabitKind.NEGATIVE, createdOn = d("2025-01-01"))
        assertNull(HabitHistory(avoid, emptyList(), MONDAY, TODAY, loadedFrom = window).currentStreakOrNull())
        val relapse = listOf(Entry(d("2026-11-15"), n("1")))
        assertEquals(4, HabitHistory(avoid, relapse, MONDAY, TODAY, loadedFrom = window).currentStreakOrNull())
        val weekly = habit(schedule = Schedule.TimesPerWeek(1), createdOn = d("2025-01-01"))
        assertNull(HabitHistory(weekly, everyDay(window, TODAY), MONDAY, TODAY, loadedFrom = window).currentStreakOrNull())
    }

    @Test
    fun `primeiro registro fora da janela conta para o inicio`() {
        val h = habit(createdOn = d("2026-11-10"))
        val hist = HabitHistory(h, emptyList(), MONDAY, TODAY, loadedFrom = d("2026-11-01"), firstEntry = d("2026-10-01"))
        assertEquals(d("2026-10-01"), hist.startedAt)
    }
}
