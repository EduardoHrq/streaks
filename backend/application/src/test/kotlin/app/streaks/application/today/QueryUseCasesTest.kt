package app.streaks.application.today

import app.streaks.application.habit.UseCases
import app.streaks.application.habit.command
import app.streaks.application.habit.d
import app.streaks.application.habit.n
import app.streaks.application.habit.quantity
import app.streaks.application.habit.user
import app.streaks.application.shared.historyOf
import app.streaks.domain.habit.TimeSlot
import app.streaks.domain.history.AgendaSectionKind
import app.streaks.domain.history.DayState
import app.streaks.domain.history.currentStreak
import app.streaks.domain.history.stats
import app.streaks.domain.history.strength
import app.streaks.domain.shared.DomainError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import java.time.LocalTime

class QueryUseCasesTest {
    private val u = UseCases()
    private val me = user(1)

    @Test
    fun `intervalo de historico limitado a 400 dias`() {
        val h = u.create(me, command())
        val error = assertFailsWith<DomainError.Invalid> { u.historyOf(me, h.id, d("2025-10-15"), d("2026-11-19")) }
        assertEquals("range", error.field)
        assertEquals(400, u.historyOf(me, h.id, d("2025-10-16"), d("2026-11-19")).size)
        assertFailsWith<DomainError.Invalid> { u.historyOf(me, h.id, d("2026-11-19"), d("2026-11-18")) }
    }

    @Test
    fun `estatisticas do habito`() {
        val h = u.create(me, command())
        u.setEntry(me, h.id, d("2026-11-18"), n("1"), emptySet())
        u.setEntry(me, h.id, d("2026-11-19"), n("1"), emptySet())
        val stats = u.statsOf(me, h.id)
        assertEquals(2, stats.currentStreak)
        assertEquals(100, stats.strength)
    }

    @Test
    fun `today traz 7 celulas da semana e a ultima e hoje`() {
        val h = u.create(me, command())
        u.setEntry(me, h.id, d("2026-11-18"), n("1"), emptySet())
        val week = u.today(me).items.single().week
        assertEquals((13..19).map { d("2026-11-%02d".format(it)) }, week.map { it.date })
        assertEquals(DayState.DONE, week[5].state)
        assertEquals(DayState.TODAY_PENDING, week[6].state)
    }

    @Test
    fun `sequencia maior que a janela do Hoje vem do historico completo`() {
        val h = u.create(me, command())
        (0L..450L).forEach { u.setEntry(me, h.id, d("2026-11-19").minusDays(it), n("1"), emptySet()) }
        assertEquals(451, u.today(me).items.single().currentStreak)
    }

    @Test
    fun `quebra recente nao carrega o historico completo`() {
        val h = u.create(me, command())
        (600L..620L).forEach { u.setEntry(me, h.id, d("2026-11-19").minusDays(it), n("1"), emptySet()) }
        (1L..30L).filter { it != 5L }.forEach { u.setEntry(me, h.id, d("2026-11-19").minusDays(it), n("1"), emptySet()) }
        u.entries.fullLoads = 0
        val item = u.today(me).items.single()
        assertEquals(4, item.currentStreak)
        assertEquals(0, u.entries.fullLoads)
        assertEquals(7, item.week.size)
    }
    @Test
    fun `today de um dia passado usa a celula e a semana daquele dia`() {
        val h = u.create(me, command())
        u.setEntry(me, h.id, d("2026-11-17"), n("1"), emptySet())
        u.setEntry(me, h.id, d("2026-11-18"), n("1"), emptySet())
        u.setEntry(me, h.id, d("2026-11-19"), n("1"), emptySet())
        val view = u.today(me, d("2026-11-17"))
        val item = view.items.single()
        assertEquals(d("2026-11-17"), view.date)
        assertEquals(d("2026-11-17"), item.cell.date)
        assertEquals(DayState.DONE, item.cell.state)
        assertEquals((11..17).map { d("2026-11-%02d".format(it)) }, item.week.map { it.date })
        assertEquals(u.today(me).items.single().currentStreak, item.currentStreak)
        assertEquals(3, item.currentStreak)
    }

    @Test
    fun `today no futuro nao deixa somar`() {
        u.create(me, command(goal = quantity("2000", "250")))
        val item = u.today(me, d("2026-11-21")).items.single()
        assertFalse(item.canIncrement)
        assertEquals(DayState.FUTURE, item.cell.state)
    }

    @Test
    fun `today traz secoes e resumo da semana`() {
        val h = u.create(me, command(times = listOf(TimeSlot(LocalTime.of(10, 0)))))
        val view = u.today(me)
        val section = view.sections.single()
        assertEquals(AgendaSectionKind.TIMED, section.kind)
        assertEquals(LocalTime.of(10, 0), section.start)
        assertEquals(listOf(h.id), section.rows.map { it.habitId })
        assertEquals((16..22).map { d("2026-11-%02d".format(it)) }, view.weekSummary.days.map { it.date })
    }

    @Test
    fun `data fora da janela de 400 dias`() {
        val h = u.create(me, command())
        val day = d("2026-11-19").minusDays(500)
        u.setEntry(me, h.id, day, n("1"), emptySet())
        assertEquals(DayState.DONE, u.today(me, day).items.single().cell.state)
    }
}
