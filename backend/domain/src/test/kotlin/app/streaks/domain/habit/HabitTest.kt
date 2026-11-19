package app.streaks.domain.habit

import java.time.DayOfWeek
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class HabitTest {

    private fun invalid(field: String, block: () -> Unit) {
        val error = assertFailsWith<DomainError.Invalid> { block() }
        assertEquals(field, error.field)
    }

    @Test
    fun `name vazio ou com mais de 80 caracteres e invalido`() {
        invalid("name") { habit(name = " ") }
        invalid("name") { habit(name = "x".repeat(81)) }
        assertEquals("x".repeat(80), habit(name = "x".repeat(80)).name)
    }

    @Test
    fun `vezes por periodo fora do intervalo sao invalidas`() {
        invalid("schedule") { Schedule.TimesPerWeek(0) }
        invalid("schedule") { Schedule.TimesPerWeek(8) }
        invalid("schedule") { Schedule.TimesPerMonth(32) }
    }

    @Test
    fun `dias da semana vazio e cada N invalidos`() {
        invalid("schedule") { Schedule.Weekdays(emptySet()) }
        invalid("schedule") { Schedule.EveryN(0, ScheduleUnit.DAYS, d("2026-11-01")) }
        invalid("schedule") { Schedule.EveryN(1, ScheduleUnit.DAYS, d("2026-11-01"), monthWeekday = true) }
        Schedule.Weekdays(setOf(DayOfWeek.MONDAY))
        Schedule.EveryN(1, ScheduleUnit.MONTHS, d("2026-11-01"), monthWeekday = true)
    }

    @Test
    fun `regras da meta`() {
        invalid("goal") { quantity("0", GoalMode.REACH) }
        invalid("goal") { quantity("0", GoalMode.AT_MOST) }
        invalid("goal") { quantity("8", increment = "0") }
        assertEquals(n("0"), quantity("0", GoalMode.ANY_AMOUNT).target)
    }

    @Test
    fun `valores com mais de 3 casas ou grandes demais sao invalidos`() {
        invalid("goal") { quantity("0.0004") }
        invalid("goal") { quantity("8", increment = "0.0001") }
        invalid("goal") { quantity("1000000000") }
        assertEquals(n("0.125"), quantity("0.125").target)
    }

    @Test
    fun `NEGATIVE ignora a meta recebida`() {
        val h = habit(kind = HabitKind.NEGATIVE, goal = quantity("8"))
        assertEquals(Goal.SINGLE, h.goal)
    }

    @Test
    fun `checklist so em POSITIVE com 1 a 20 etapas e required valido`() {
        invalid("checklist") { habit(kind = HabitKind.QUANTITATIVE, goal = quantity("8"), checklist = checklist(2)) }
        invalid("checklist") { checklist(0) }
        invalid("checklist") { checklist(21) }
        invalid("checklist") { checklist(3, required = 0) }
        invalid("checklist") { checklist(3, required = 4) }
        assertEquals(2, habit(checklist = checklist(3, required = 2)).checklist?.required)
    }

    @Test
    fun `changeTarget registra historico e substitui mudanca no mesmo dia`() {
        val h = habit(kind = HabitKind.QUANTITATIVE, goal = quantity("8"))
        val changed = h.changeTarget(n("10"), d("2026-11-10"))
        assertEquals(listOf(GoalChange(d("2026-11-10"), n("10"), n("8"))), changed.goalHistory)
        assertEquals(n("10"), changed.goal.target)

        val again = changed.changeTarget(n("12"), d("2026-11-10"))
        assertEquals(listOf(GoalChange(d("2026-11-10"), n("12"), n("8"))), again.goalHistory)
    }
}
