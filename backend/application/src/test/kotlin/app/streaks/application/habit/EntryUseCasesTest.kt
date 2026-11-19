package app.streaks.application.habit

import app.streaks.domain.habit.DayState
import app.streaks.domain.habit.DomainError
import app.streaks.domain.habit.HabitKind
import app.streaks.domain.habit.SubstepId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class EntryUseCasesTest {
    private val u = UseCases()
    private val me = user(1)

    @Test
    fun `data futura no fuso do usuario e recusada`() {
        val h = u.create(me, command())
        assertFailsWith<DomainError.FutureDate> { u.setEntry(me, h.id, d("2026-11-20"), n("1"), emptySet()) }
        assertEquals(DayState.DONE, u.setEntry(me, h.id, d("2026-11-19"), n("1"), emptySet()).cell.state)
    }

    @Test
    fun `registro antes da criacao antecipa o inicio`() {
        val h = u.create(me, command())
        u.setEntry(me, h.id, d("2026-11-01"), n("1"), emptySet())
        val cells = u.historyOf(me, h.id, d("2026-11-01"), d("2026-11-02"))
        assertEquals(listOf(DayState.DONE, DayState.MISSED), cells.map { it.state })
    }

    @Test
    fun `zero sem etapas apaga o registro`() {
        val h = u.create(me, command())
        u.setEntry(me, h.id, d("2026-11-19"), n("1"), emptySet())
        u.setEntry(me, h.id, d("2026-11-19"), n("0"), emptySet())
        assertTrue(u.entries.items.isEmpty())
    }

    @Test
    fun `etapa desconhecida e invalida`() {
        val h = u.create(me, command(checklistTitles = listOf("A")))
        val error = assertFailsWith<DomainError.Invalid> {
            u.setEntry(me, h.id, d("2026-11-19"), n("0"), setOf(SubstepId("nope")))
        }
        assertEquals("steps", error.field)
    }

    @Test
    fun `valor com mais de 3 casas e recusado`() {
        val h = u.create(me, command(kind = HabitKind.QUANTITATIVE, goal = quantity("8")))
        val error = assertFailsWith<DomainError.Invalid> { u.setEntry(me, h.id, d("2026-11-19"), n("0.0004"), emptySet()) }
        assertEquals("value", error.field)
    }

    @Test
    fun `incremento idempotente por chave`() {
        val h = u.create(me, command(kind = HabitKind.QUANTITATIVE, goal = quantity("2000", "250")))
        u.increment(me, h.id, d("2026-11-19"), "k1")
        u.increment(me, h.id, d("2026-11-19"), "k1")
        assertEquals(0, n("250").compareTo(u.entries.list(h.id).single().value))
        u.increment(me, h.id, d("2026-11-19"), "k2")
        assertEquals(0, n("500").compareTo(u.entries.list(h.id).single().value))
    }

    @Test
    fun `apagar registro devolve o dia atualizado`() {
        val h = u.create(me, command())
        u.setEntry(me, h.id, d("2026-11-19"), n("1"), emptySet())
        assertEquals(DayState.TODAY_PENDING, u.deleteEntry(me, h.id, d("2026-11-19")).cell.state)
    }
}
