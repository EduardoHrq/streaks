package app.streaks.domain.history

import app.streaks.domain.habit.Checklist
import app.streaks.domain.habit.Substep
import app.streaks.domain.habit.TimeSlot
import app.streaks.domain.habit.habit
import app.streaks.domain.shared.SubstepId
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

class AgendaTest {
    private fun t(h: Int, m: Int = 0) = TimeSlot(LocalTime.of(h, m))
    private val s1 = SubstepId("s1")
    private val s2 = SubstepId("s2")
    private val s3 = SubstepId("s3")

    private val a = habit().copy(sortOrder = 0)
    private val b = habit(times = listOf(t(15), t(10))).copy(sortOrder = 1)
    private val c = habit(
        checklist = Checklist(listOf(Substep(s1, "Manhã", t(10)), Substep(s2, "Noite", t(22)), Substep(s3, "Extra")), null),
    ).copy(sortOrder = 2)
    private val d = habit(checklist = Checklist(listOf(Substep(s1, "Um"), Substep(s2, "Dois")), null)).copy(sortOrder = 3)
    private val e = habit(times = listOf(t(8))).copy(sortOrder = 4)

    @Test
    fun `monta as secoes da agenda`() {
        val agenda = agendaOf(
            listOf(
                AgendaInput(e, false, emptySet()),
                AgendaInput(d, true, emptySet()),
                AgendaInput(c, true, setOf(s1)),
                AgendaInput(b, true, emptySet()),
                AgendaInput(a, true, emptySet()),
            ),
        )
        assertEquals(
            listOf(
                AgendaSection(
                    AgendaSectionKind.ANYTIME, null,
                    listOf(AgendaRow(a.id, null, null, null), AgendaRow(c.id, s3, null, false), AgendaRow(d.id, null, null, null)),
                ),
                AgendaSection(
                    AgendaSectionKind.TIMED, LocalTime.of(10, 0),
                    listOf(AgendaRow(b.id, null, t(10), null), AgendaRow(c.id, s1, t(10), true)),
                ),
                AgendaSection(AgendaSectionKind.TIMED, LocalTime.of(15, 0), listOf(AgendaRow(b.id, null, t(15), null))),
                AgendaSection(AgendaSectionKind.TIMED, LocalTime.of(22, 0), listOf(AgendaRow(c.id, s2, t(22), false))),
                AgendaSection(AgendaSectionKind.OFF_DAY, null, listOf(AgendaRow(e.id, null, null, null))),
            ),
            agenda,
        )
    }

    @Test
    fun `sem nada devido so ha OFF_DAY`() {
        val agenda = agendaOf(listOf(AgendaInput(b, false, emptySet()), AgendaInput(a, false, emptySet())))
        assertEquals(listOf(AgendaSectionKind.OFF_DAY), agenda.map { it.kind })
        assertEquals(listOf(a.id, b.id), agenda.single().rows.map { it.habitId })
    }

    @Test
    fun `checkedSteps com id que nao existe e ignorado`() {
        val agenda = agendaOf(listOf(AgendaInput(c, true, setOf(SubstepId("fantasma")))))
        assertEquals(listOf(false, false, false), agenda.flatMap { it.rows }.map { it.stepDone })
    }
}
