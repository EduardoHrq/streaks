package app.streaks.application.habit

import app.streaks.domain.habit.DayState
import app.streaks.domain.habit.DomainError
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
}
