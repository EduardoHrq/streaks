package app.streaks.domain.habit

import kotlin.test.Test
import kotlin.test.assertEquals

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
    fun `totais no intervalo`() {
        val h = history(
            habit(createdOn = d("2026-11-01")),
            done("2026-11-10", "2026-11-12", "2026-11-14", "2026-11-16", "2026-11-18"),
        )
        val totals = h.totals(d("2026-11-10"), d("2026-11-19"))
        assertEquals(5, totals.doneDays)
        assertEquals(10, totals.dueDays)
        assertEquals(0, totals.amount.signum())
        assertEquals(0.5, totals.rate)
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
}
