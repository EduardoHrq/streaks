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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StatsTest {
    private fun everyDay(from: java.time.LocalDate) =
        generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(TODAY) }
            .map { Entry(it, n("1")) }.toList()

    @Test
    fun `tudo feito da 100`() {
        val created = TODAY.minusDays(120)
        assertEquals(100, history(habit(createdOn = created), everyDay(created)).strength())
    }

    @Test
    fun `nada feito da 0`() {
        assertEquals(0, history(habit(createdOn = d("2026-10-20"))).strength())
    }

    @Test
    fun `peso decai com meia vida de 12 dias`() {
        assertEquals(51, history(habit(createdOn = d("2026-11-18")), done("2026-11-19")).strength())
    }

    @Test
    fun `quantidade parcial vale a fracao`() {
        val h = habit(kind = HabitKind.QUANTITATIVE, goal = quantity("8"), createdOn = TODAY)
        assertEquals(50, history(h, listOf(Entry(TODAY, n("4")))).strength())
    }

    @Test
    fun `no maximo acima do limite vale 0`() {
        val h = habit(kind = HabitKind.QUANTITATIVE, goal = quantity("2", GoalMode.AT_MOST), createdOn = TODAY)
        assertEquals(0, history(h, listOf(Entry(TODAY, n("3")))).strength())
    }

    @Test
    fun `forca usa a meta vigente de cada dia`() {
        val h = habit(kind = HabitKind.QUANTITATIVE, goal = quantity("8"), createdOn = d("2026-11-18"))
            .changeTarget(n("10"), TODAY)
        val entries = listOf(Entry(d("2026-11-18"), n("8")), Entry(TODAY, n("5")))
        assertEquals(74, history(h, entries).strength())
    }

    @Test
    fun `cada N feito adiantado conta como cumprido`() {
        val s = Schedule.EveryN(3, ScheduleUnit.DAYS, d("2026-10-01"))
        val early = generateSequence(d("2026-10-03")) { it.plusDays(3) }.takeWhile { !it.isAfter(TODAY) }
            .map { Entry(it, n("1")) }.toList()
        val h = history(habit(schedule = s, createdOn = d("2026-10-01")), early)
        assertTrue(h.strength() >= 95, "strength ${h.strength()}")
        val last30 = h.totals(TODAY.minusDays(29), TODAY)
        assertEquals(last30.dueDays, last30.doneDays)
        assertEquals(1.0, last30.rate)
    }

    @Test
    fun `taxa nunca passa de 100 por cento`() {
        val h = history(habit(schedule = Schedule.Weekdays(setOf(java.time.DayOfWeek.MONDAY)), createdOn = d("2026-10-21")),
            everyDay(d("2026-10-21")))
        val last30 = h.totals(TODAY.minusDays(29), TODAY)
        assertEquals(last30.dueDays, last30.doneDays)
        assertEquals(1.0, last30.rate)
    }

    @Test
    fun `hoje pendente nao derruba a forca`() {
        val created = TODAY.minusDays(120)
        assertEquals(100, history(habit(createdOn = created), everyDay(created).dropLast(1)).strength())
    }

    @Test
    fun `semana em andamento nao derruba a forca`() {
        val mondays = generateSequence(d("2026-10-05")) { it.plusWeeks(1) }.takeWhile { !it.isAfter(TODAY) }.toList()
        val entries = mondays.flatMap { listOf(Entry(it, n("1")), Entry(it.plusDays(1), n("1"))) }
            .filter { !it.day.isAfter(d("2026-11-16")) }
        val h = history(habit(schedule = Schedule.TimesPerWeek(2), createdOn = d("2026-10-05")), entries)
        assertEquals(100, h.strength())
    }

    @Test
    fun `totais no intervalo`() {
        val h = history(
            habit(createdOn = d("2026-11-01")),
            done("2026-11-10", "2026-11-12", "2026-11-14", "2026-11-16", "2026-11-18"),
        )
        val totals = h.totals(d("2026-11-10"), d("2026-11-19"))
        assertEquals(5, totals.doneDays)
        assertEquals(9, totals.dueDays) // hoje (19) ainda sem registro fica de fora
        assertEquals(0, totals.amount.signum())
        assertEquals(5.0 / 9, totals.rate)
    }

    @Test
    fun `stats junta tudo`() {
        val h = habit(kind = HabitKind.QUANTITATIVE, goal = quantity("8"), createdOn = d("2026-11-18"))
        val stats = history(h, listOf(Entry(d("2026-11-18"), n("8")), Entry(TODAY, n("3")))).stats()
        assertEquals(1, stats.currentStreak)
        assertEquals(1, stats.longestStreak)
        assertEquals(1, stats.totalDoneDays)
        assertEquals(0, n("11").compareTo(stats.totalAmount))
    }

    @Test
    fun `stats traz startedAt`() {
        val h = habit(createdOn = d("2026-11-10"))
        assertEquals(d("2026-11-10"), history(h).stats().startedAt)
        assertEquals(d("2026-11-03"), history(h, done("2026-11-03")).stats().startedAt)
    }
}
