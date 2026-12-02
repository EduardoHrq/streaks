package app.streaks.application.habit

import app.streaks.application.shared.historyOf
import app.streaks.domain.habit.Goal
import app.streaks.domain.habit.GoalChange
import app.streaks.domain.habit.HabitKind
import app.streaks.domain.habit.Schedule
import app.streaks.domain.habit.TimeSlot
import app.streaks.domain.habit.targetOn
import app.streaks.domain.history.DayState
import app.streaks.domain.shared.DomainError
import app.streaks.domain.shared.ErrorCode
import java.time.DayOfWeek
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class HabitUseCasesTest {
    private val u = UseCases()
    private val me = user(1)
    private val other = user(2)

    @Test
    fun `criar usa hoje no fuso do usuario e ordem no fim`() {
        val a = u.create(me, command("A"))
        val b = u.create(me, command("B"))
        assertEquals(d("2026-11-19"), a.createdOn)
        assertEquals(listOf(0, 1), listOf(a.sortOrder, b.sortOrder))
    }

    @Test
    fun `checklist mantem o id de quem vem com id e cria as novas`() {
        val h = u.create(me, command(checklistTitles = listOf("Alongar", "Correr")))
        val correr = h.checklist!!.steps.first { it.title == "Correr" }.id
        val edited = u.update(me, h.id, h.version,
            command(checklistSteps = listOf(StepInput(correr.value, "Correr"), StepInput(null, "Banho"))))
        assertEquals(correr, edited.checklist!!.steps.first { it.title == "Correr" }.id)
        assertEquals(2, edited.checklist!!.steps.size)
    }

    @Test
    fun `renomear etapa com id mantem o id e o dia passado continua DONE`() {
        val h = u.create(me, command(checklistTitles = listOf("Alongar", "Correr")))
        val (a, c) = h.checklist!!.steps
        u.setEntry(me, h.id, d("2026-11-18"), n("0"), setOf(a.id, c.id))
        val edited = u.update(me, h.id, h.version,
            command(checklistSteps = listOf(StepInput(a.id.value, "Alongar bem"), StepInput(c.id.value, "Correr"))))
        assertEquals(listOf(a.id, c.id), edited.checklist!!.steps.map { it.id })
        assertEquals("Alongar bem", edited.checklist!!.steps.first().title)
        assertEquals(DayState.DONE, u.historyOf(me, h.id, d("2026-11-18"), d("2026-11-18")).single().state)
    }

    @Test
    fun `id de etapa desconhecido e recusado`() {
        val h = u.create(me, command(checklistTitles = listOf("Alongar")))
        val error = assertFailsWith<DomainError.Invalid> {
            u.update(me, h.id, h.version, command(checklistSteps = listOf(StepInput("nao-existe", "X"))))
        }
        assertEquals("checklist.steps", error.field)
        assertEquals(ErrorCode.CHECKLIST_STEPS_UNKNOWN_ID, error.code)
    }

    @Test
    fun `duas etapas com o mesmo titulo sao aceitas`() {
        val h = u.create(me, command(checklistTitles = listOf("Série", "Série")))
        assertEquals(2, h.checklist!!.steps.map { it.id }.toSet().size)
    }

    @Test
    fun `criar e editar guardam descricao e allowExtra`() {
        val h = u.create(me, command(kind = HabitKind.QUANTITATIVE, goal = quantity("2000"), description = "Uma garrafa", allowExtra = true))
        assertEquals("Uma garrafa", h.description)
        assertTrue(h.allowExtra)
        val edited = u.update(me, h.id, h.version, command(kind = HabitKind.QUANTITATIVE, goal = quantity("2000"), description = "  Duas  "))
        assertEquals("Duas", edited.description)
        assertEquals(false, edited.allowExtra)
    }

    @Test
    fun `criar e editar preserva horarios e horario das etapas`() {
        val t10 = TimeSlot(LocalTime.of(10, 0), 60)
        val t22 = TimeSlot(LocalTime.of(22, 0))
        val h = u.create(me, command(times = listOf(t22, t10)))
        assertEquals(listOf(t10, t22), h.times)
        val edited = u.update(me, h.id, h.version, command(times = listOf(t22, TimeSlot(LocalTime.of(8, 30)), t10)))
        assertEquals(listOf(LocalTime.of(8, 30), LocalTime.of(10, 0), LocalTime.of(22, 0)), edited.times.map { it.start })
        assertEquals(emptyList(), u.update(me, h.id, edited.version, command()).times)

        val c = u.create(me, command(checklistSteps = listOf(StepInput(null, "Alongar", TimeSlot(LocalTime.of(7, 0), 15)), StepInput(null, "Correr"))))
        val (a, r) = c.checklist!!.steps
        assertEquals(TimeSlot(LocalTime.of(7, 0), 15), a.time)
        assertEquals(null, r.time)
        val moved = u.update(me, c.id, c.version, command(checklistSteps = listOf(
            StepInput(a.id.value, "Alongar", TimeSlot(LocalTime.of(9, 0))), StepInput(r.id.value, "Correr", TimeSlot(LocalTime.of(18, 0), 30)))))
        assertEquals(listOf(a.id, r.id), moved.checklist!!.steps.map { it.id })
        assertEquals(listOf(TimeSlot(LocalTime.of(9, 0)), TimeSlot(LocalTime.of(18, 0), 30)), moved.checklist!!.steps.map { it.time })
    }

    @Test
    fun `editar com cor ou icone fora do formato e recusado`() {
        val h = u.create(me, command())
        val color = assertFailsWith<DomainError.Invalid> { u.update(me, h.id, h.version, command(color = "url(https://x/t)")) }
        assertEquals(ErrorCode.HABIT_COLOR_FORMAT, color.code)
        val icon = assertFailsWith<DomainError.Invalid> { u.update(me, h.id, h.version, command(icon = "<img>")) }
        assertEquals(ErrorCode.HABIT_ICON_FORMAT, icon.code)
    }

    @Test
    fun `versao velha da conflito`() {
        val h = u.create(me, command())
        u.update(me, h.id, h.version, command("Novo"))
        assertFailsWith<DomainError.Conflict> { u.update(me, h.id, h.version, command("De novo")) }
    }

    @Test
    fun `mudar a meta preserva o passado`() {
        val h = u.create(me, command(kind = HabitKind.QUANTITATIVE, goal = quantity("8")))
        u.setEntry(me, h.id, d("2026-11-18"), n("8"), emptySet())
        val edited = u.update(me, h.id, h.version, command(kind = HabitKind.QUANTITATIVE, goal = quantity("10")))
        assertEquals(listOf(GoalChange(d("2026-11-19"), n("10"), n("8"))), edited.goalHistory)
        val cells = u.historyOf(me, h.id, d("2026-11-18"), d("2026-11-18"))
        assertEquals(DayState.DONE, cells.single().state)
    }

    @Test
    fun `trocar quantidade por evitar zera a meta`() {
        val h = u.create(me, command(kind = HabitKind.QUANTITATIVE, goal = quantity("8")))
        val edited = u.update(me, h.id, h.version, command(kind = HabitKind.NEGATIVE, goal = quantity("8")))
        assertEquals(Goal.SINGLE, edited.goal)
    }

    @Test
    fun `ida e volta por evitar mantem a meta coerente`() {
        val h = u.create(me, command(kind = HabitKind.QUANTITATIVE, goal = quantity("8")))
        var cur = u.update(me, h.id, h.version, command(kind = HabitKind.QUANTITATIVE, goal = quantity("10")))
        cur = u.update(me, h.id, cur.version, command(kind = HabitKind.NEGATIVE))
        cur = u.update(me, h.id, cur.version, command(kind = HabitKind.POSITIVE))
        assertEquals(0, cur.goal.target.compareTo(cur.targetOn(d("2026-11-19"))))
        assertEquals(DayState.DONE, u.setEntry(me, h.id, d("2026-11-19"), n("1"), emptySet()).cell.state)
    }

    @Test
    fun `hábito de outro usuário nao existe`() {
        val h = u.create(me, command())
        assertFailsWith<DomainError.NotFound> { u.update(other, h.id, h.version, command()) }
        assertFailsWith<DomainError.NotFound> { u.setEntry(other, h.id, d("2026-11-19"), n("1"), emptySet()) }
        assertFailsWith<DomainError.NotFound> { u.historyOf(other, h.id, d("2026-11-19"), d("2026-11-19")) }
        assertFailsWith<DomainError.NotFound> { u.delete(other, h.id) }
    }

    @Test
    fun `excluir e reordenar`() {
        val a = u.create(me, command("A"))
        val b = u.create(me, command("B"))
        u.reorder(me, listOf(b.id, a.id))
        assertEquals(listOf("B", "A"), u.list(me).map { it.name })
        u.delete(me, a.id)
        assertEquals(listOf("B"), u.list(me).map { it.name })
    }

    @Test
    fun `hoje lista devidos primeiro`() {
        u.create(me, command("Segundas", schedule = Schedule.Weekdays(setOf(DayOfWeek.MONDAY))))
        u.create(me, command("Diário"))
        val today = u.today(me)
        assertEquals(d("2026-11-19"), today.date)
        assertEquals(listOf("Diário" to true, "Segundas" to false), today.items.map { it.habit.name to it.due })
        assertTrue(today.items.all { it.cell.date == d("2026-11-19") })
    }
}
