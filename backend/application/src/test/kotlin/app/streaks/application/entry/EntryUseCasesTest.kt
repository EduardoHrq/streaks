package app.streaks.application.entry

import app.streaks.application.habit.UseCases
import app.streaks.application.habit.command
import app.streaks.application.habit.d
import app.streaks.application.habit.n
import app.streaks.application.habit.quantity
import app.streaks.application.habit.user
import app.streaks.application.shared.historyOf
import app.streaks.domain.habit.HabitKind
import app.streaks.domain.habit.canIncrement
import app.streaks.domain.history.DayState
import app.streaks.domain.shared.DomainError
import app.streaks.domain.shared.ErrorCode
import app.streaks.domain.shared.SubstepId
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
        assertEquals(0, n("250").compareTo(u.entries.list(me.id, h.id).single().value))
        u.increment(me, h.id, d("2026-11-19"), "k2")
        assertEquals(0, n("500").compareTo(u.entries.list(me.id, h.id).single().value))
    }

    @Test
    fun `apagar registro devolve o dia atualizado`() {
        val h = u.create(me, command())
        u.setEntry(me, h.id, d("2026-11-19"), n("1"), emptySet())
        assertEquals(DayState.TODAY_PENDING, u.deleteEntry(me, h.id, d("2026-11-19")).cell.state)
    }

    @Test
    fun `incremento que passaria da meta grava a meta`() {
        val h = u.create(me, command(kind = HabitKind.QUANTITATIVE, goal = quantity("1900", "250")))
        u.setEntry(me, h.id, d("2026-11-19"), n("1750"), emptySet())
        u.increment(me, h.id, d("2026-11-19"), "k1")
        assertEquals(0, n("1900").compareTo(u.entries.list(me.id, h.id).single().value))
    }

    @Test
    fun `incremento com a meta batida e recusado`() {
        val h = u.create(me, command(kind = HabitKind.QUANTITATIVE, goal = quantity("2000", "250")))
        u.setEntry(me, h.id, d("2026-11-19"), n("2000"), emptySet())
        val error = assertFailsWith<DomainError.Invalid> { u.increment(me, h.id, d("2026-11-19"), "k1") }
        assertEquals(ErrorCode.ENTRY_LIMIT_REACHED, error.code)
        assertEquals(0, n("2000").compareTo(u.entries.list(me.id, h.id).single().value))
    }

    @Test
    fun `PUT acima da meta sem extras e recusado`() {
        val h = u.create(me, command(kind = HabitKind.QUANTITATIVE, goal = quantity("2000", "250")))
        val error = assertFailsWith<DomainError.Invalid> { u.setEntry(me, h.id, d("2026-11-19"), n("2100"), emptySet()) }
        assertEquals("value", error.field)
        assertEquals(ErrorCode.ENTRY_LIMIT_REACHED, error.code)
    }

    @Test
    fun `com extras passa da meta`() {
        val h = u.create(me, command(kind = HabitKind.QUANTITATIVE, goal = quantity("2000", "250"), allowExtra = true))
        u.setEntry(me, h.id, d("2026-11-19"), n("2100"), emptySet())
        val view = u.increment(me, h.id, d("2026-11-19"), "k1")
        assertEquals(0, n("2350").compareTo(view.cell.value))
        assertTrue(view.canIncrement)
    }

    @Test
    fun `DayView e Hoje trazem canIncrement`() {
        val h = u.create(me, command(kind = HabitKind.QUANTITATIVE, goal = quantity("2000", "250")))
        assertTrue(u.setEntry(me, h.id, d("2026-11-19"), n("1000"), emptySet()).canIncrement)
        assertEquals(false, u.setEntry(me, h.id, d("2026-11-19"), n("2000"), emptySet()).canIncrement)
        assertEquals(false, u.today(me).items.single().canIncrement)
    }

    @Test
    fun `depois de baixar a meta da para baixar o valor do dia mas nao subir`() {
        val h = u.create(me, command(kind = HabitKind.QUANTITATIVE, goal = quantity("2000", "250")))
        u.setEntry(me, h.id, d("2026-11-19"), n("1500"), emptySet())
        u.update(me, h.id, h.version, command(kind = HabitKind.QUANTITATIVE, goal = quantity("1000", "250")))
        assertEquals(0, n("1250").compareTo(u.setEntry(me, h.id, d("2026-11-19"), n("1250"), emptySet()).cell.value))
        val error = assertFailsWith<DomainError.Invalid> { u.setEntry(me, h.id, d("2026-11-19"), n("1400"), emptySet()) }
        assertEquals(ErrorCode.ENTRY_LIMIT_REACHED, error.code)
    }
}
