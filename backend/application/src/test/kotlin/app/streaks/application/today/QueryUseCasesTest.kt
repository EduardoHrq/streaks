package app.streaks.application.today

import app.streaks.application.habit.UseCases
import app.streaks.application.habit.command
import app.streaks.application.habit.d
import app.streaks.application.habit.n
import app.streaks.application.habit.user
import app.streaks.application.shared.historyOf
import app.streaks.domain.history.DayState
import app.streaks.domain.history.currentStreak
import app.streaks.domain.history.stats
import app.streaks.domain.history.strength
import app.streaks.domain.shared.DomainError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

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
}
