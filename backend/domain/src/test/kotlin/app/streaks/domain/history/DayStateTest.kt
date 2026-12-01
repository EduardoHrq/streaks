package app.streaks.domain.history

import app.streaks.domain.entry.Entry
import app.streaks.domain.entry.Progress
import app.streaks.domain.habit.GoalMode
import app.streaks.domain.habit.HabitKind
import app.streaks.domain.habit.Schedule
import app.streaks.domain.habit.ScheduleUnit
import app.streaks.domain.habit.TODAY
import app.streaks.domain.habit.checklist
import app.streaks.domain.habit.d
import app.streaks.domain.habit.done
import app.streaks.domain.habit.habit
import app.streaks.domain.habit.history
import app.streaks.domain.habit.n
import app.streaks.domain.habit.quantity
import app.streaks.domain.history.DayState.BEFORE_START
import app.streaks.domain.history.DayState.COVERED
import app.streaks.domain.history.DayState.DONE
import app.streaks.domain.history.DayState.FUTURE
import app.streaks.domain.history.DayState.MISSED
import app.streaks.domain.history.DayState.OFF
import app.streaks.domain.history.DayState.PARTIAL
import app.streaks.domain.history.DayState.RELAPSE
import app.streaks.domain.history.DayState.TODAY_PENDING
import app.streaks.domain.shared.SubstepId
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.WEDNESDAY
import kotlin.test.Test
import kotlin.test.assertEquals

class DayStateTest {
    private fun HabitHistory.state(iso: String) = cell(d(iso)).state

    @Test
    fun `diario positivo`() {
        val h = history(habit(createdOn = d("2026-11-10")), done("2026-11-17"))
        assertEquals(DONE, h.state("2026-11-17"))
        assertEquals(MISSED, h.state("2026-11-18"))
        assertEquals(TODAY_PENDING, h.state("2026-11-19"))
        assertEquals(FUTURE, h.state("2026-11-20"))
        assertEquals(BEFORE_START, h.state("2026-11-09"))
    }

    @Test
    fun `quantidade parcial`() {
        val h = history(
            habit(kind = HabitKind.QUANTITATIVE, goal = quantity("8")),
            listOf(Entry(d("2026-11-18"), n("4"))),
        )
        val cell = h.cell(d("2026-11-18"))
        assertEquals(PARTIAL, cell.state)
        assertEquals(Progress(0, 0.5), cell.progress)
        assertEquals(0, n("4").compareTo(cell.value))
    }

    @Test
    fun `dia fora da agenda`() {
        val h = history(habit(schedule = Schedule.Weekdays(setOf(MONDAY, WEDNESDAY, FRIDAY))))
        assertEquals(OFF, h.state("2026-11-17"))
    }

    @Test
    fun `semana cumprida cobre os outros dias`() {
        val h = history(habit(schedule = Schedule.TimesPerWeek(2)), done("2026-11-16", "2026-11-17"))
        assertEquals(COVERED, h.state("2026-11-18"))
        assertEquals(COVERED, h.state("2026-11-19"))
    }

    @Test
    fun `semana ainda nao cumprida`() {
        val h = history(habit(schedule = Schedule.TimesPerWeek(2)), done("2026-11-16"))
        assertEquals(OFF, h.state("2026-11-18"))
        assertEquals(TODAY_PENDING, h.state("2026-11-19"))
    }

    @Test
    fun `feito adiantado cobre o proximo dia devido`() {
        val h = history(habit(schedule = Schedule.EveryN(3, ScheduleUnit.DAYS, d("2026-11-01"))), done("2026-11-03"))
        assertEquals(DONE, h.state("2026-11-03"))
        assertEquals(COVERED, h.state("2026-11-04"))
        assertEquals(OFF, h.state("2026-11-02"))
    }

    @Test
    fun `feito no proprio dia devido nao cobre o dia devido seguinte`() {
        val h = history(habit(schedule = Schedule.EveryN(3, ScheduleUnit.DAYS, d("2026-11-01"))), done("2026-11-16"))
        assertEquals(COVERED, h.state("2026-11-17"))
        assertEquals(TODAY_PENDING, h.state("2026-11-19"))
    }

    @Test
    fun `evitar`() {
        val h = history(habit(kind = HabitKind.NEGATIVE, createdOn = d("2026-11-10")), done("2026-11-18"))
        assertEquals(RELAPSE, h.state("2026-11-18"))
        assertEquals(DONE, h.state("2026-11-17"))
        assertEquals(DONE, h.state("2026-11-19"))
        assertEquals(BEFORE_START, h.state("2026-11-09"))
    }

    @Test
    fun `registro antes da criacao antecipa o inicio`() {
        val h = history(habit(createdOn = d("2026-11-10")), done("2026-11-05"))
        assertEquals(d("2026-11-05"), h.startedAt)
        assertEquals(MISSED, h.state("2026-11-06"))
    }

    @Test
    fun `meta alterada no meio do historico`() {
        val habit = habit(kind = HabitKind.QUANTITATIVE, goal = quantity("8")).changeTarget(n("10"), d("2026-11-10"))
        val h = history(habit, listOf(Entry(d("2026-11-09"), n("9")), Entry(d("2026-11-12"), n("9"))))
        assertEquals(DONE, h.state("2026-11-09"))
        assertEquals(PARTIAL, h.state("2026-11-12"))
    }

    @Test
    fun `cells devolve um por dia`() {
        val h = history(habit(createdOn = d("2026-11-10")))
        assertEquals(10, h.cells(d("2026-11-10"), d("2026-11-19")).size)
    }

    @Test
    fun `devido hoje`() {
        assertEquals(true, history(habit()).isDueToday())
        assertEquals(false, history(habit(schedule = Schedule.Weekdays(setOf(MONDAY)))).isDueToday())
        assertEquals(false, history(habit(schedule = Schedule.TimesPerWeek(1)), done("2026-11-16")).isDueToday())
        assertEquals(true, history(habit(schedule = Schedule.TimesPerWeek(1)), done("2026-11-16", "2026-11-19")).isDueToday())
    }

    @Test
    fun `no maximo com extras acima do limite fecha o dia como DONE`() {
        val h = habit(kind = HabitKind.QUANTITATIVE, goal = quantity("3", GoalMode.AT_MOST), allowExtra = true)
        val yesterday = TODAY.minusDays(1)
        val hist = history(h, listOf(Entry(yesterday, n("4")), Entry(TODAY, n("4"))))
        assertEquals(DayState.DONE, hist.cell(yesterday).state)
        assertEquals(DayState.PARTIAL, hist.cell(TODAY).state)
        assertEquals(1.0, hist.cell(TODAY).progress!!.fraction)
    }

    @Test
    fun `no maximo hoje fica em andamento com o limite usado e passado vira DONE`() {
        val h = habit(kind = HabitKind.QUANTITATIVE, goal = quantity("3", GoalMode.AT_MOST))
        val yesterday = TODAY.minusDays(1)
        val hist = history(h, listOf(Entry(yesterday, n("1")), Entry(TODAY, n("1"))))
        val today = hist.cell(TODAY)
        assertEquals(DayState.PARTIAL, today.state)
        assertEquals(0, today.progress!!.laps)
        assertEquals(1.0 / 3, today.progress!!.fraction, 1e-9)
        assertEquals(DayState.DONE, hist.cell(yesterday).state)
    }

    @Test
    fun `celula traz as etapas do dia`() {
        val h = habit(checklist = checklist(3, required = 2))
        val entry = Entry(TODAY, n("0"), setOf(SubstepId("s1")))
        assertEquals(setOf(SubstepId("s1")), history(h, listOf(entry)).cell(TODAY).steps)
        assertEquals(emptySet<SubstepId>(), history(h).cell(TODAY).steps)
    }

    @Test
    fun `celula deixa de fora etapas que sairam do checklist`() {
        val h = habit(checklist = checklist(2))
        val entry = Entry(TODAY, n("0"), setOf(SubstepId("s1"), SubstepId("apagada")))
        assertEquals(setOf(SubstepId("s1")), history(h, listOf(entry)).cell(TODAY).steps)
    }

    @Test
    fun `celula sem checklist nao traz etapas`() {
        val entry = Entry(TODAY, n("1"), setOf(SubstepId("velha")))
        assertEquals(emptySet<SubstepId>(), history(habit(), listOf(entry)).cell(TODAY).steps)
    }
}
