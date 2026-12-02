package app.streaks.domain.habit

import app.streaks.domain.shared.DomainError
import app.streaks.domain.shared.ErrorCode
import app.streaks.domain.shared.SubstepId
import java.time.DayOfWeek
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class HabitTest {

    private fun invalid(field: String, code: String, block: () -> Unit) {
        val error = assertFailsWith<DomainError.Invalid> { block() }
        assertEquals(field, error.field)
        assertEquals(code, error.code)
    }

    @Test
    fun `name vazio ou com mais de 80 caracteres e invalido`() {
        invalid("name", ErrorCode.HABIT_NAME_LENGTH) { habit(name = " ") }
        invalid("name", ErrorCode.HABIT_NAME_LENGTH) { habit(name = "x".repeat(81)) }
        assertEquals("x".repeat(80), habit(name = "x".repeat(80)).name)
    }

    @Test
    fun `cor so em hexadecimal de 3 ou 6 digitos`() {
        invalid("color", ErrorCode.HABIT_COLOR_FORMAT) { habit(color = "red") }
        invalid("color", ErrorCode.HABIT_COLOR_FORMAT) { habit(color = "#3b82f6; background:url(https://x/t)") }
        invalid("color", ErrorCode.HABIT_COLOR_FORMAT) { habit(color = "#12345") }
        invalid("color", ErrorCode.HABIT_COLOR_FORMAT) { habit(color = "#" + "0".repeat(5000)) }
        assertEquals("#000", habit(color = "#000").color)
        assertEquals("#60A5fa", habit(color = "#60A5fa").color)
    }

    @Test
    fun `icone so com letras minusculas numeros e hifen ate 40 caracteres`() {
        invalid("icon", ErrorCode.HABIT_ICON_FORMAT) { habit(icon = "<svg onload=alert(1)>") }
        invalid("icon", ErrorCode.HABIT_ICON_FORMAT) { habit(icon = "") }
        invalid("icon", ErrorCode.HABIT_ICON_FORMAT) { habit(icon = "Book") }
        invalid("icon", ErrorCode.HABIT_ICON_FORMAT) { habit(icon = "a".repeat(41)) }
        assertEquals("book-open", habit(icon = "book-open").icon)
        assertEquals("x", habit(icon = "x").icon)
    }

    @Test
    fun `vezes por periodo fora do intervalo sao invalidas`() {
        invalid("schedule.times", "schedule.timesPerWeek.range") { Schedule.TimesPerWeek(0) }
        invalid("schedule.times", "schedule.timesPerWeek.range") { Schedule.TimesPerWeek(8) }
        invalid("schedule.times", "schedule.timesPerMonth.range") { Schedule.TimesPerMonth(32) }
    }

    @Test
    fun `dias da semana vazio e cada N invalidos`() {
        invalid("schedule.weekdays", "schedule.weekdays.empty") { Schedule.Weekdays(emptySet()) }
        invalid("schedule.every", "schedule.every.min") { Schedule.EveryN(0, ScheduleUnit.DAYS, d("2026-11-01")) }
        invalid("schedule.monthWeekday", "schedule.monthWeekday.unit") {
            Schedule.EveryN(1, ScheduleUnit.DAYS, d("2026-11-01"), monthWeekday = true)
        }
        Schedule.Weekdays(setOf(DayOfWeek.MONDAY))
        Schedule.EveryN(1, ScheduleUnit.MONTHS, d("2026-11-01"), monthWeekday = true)
    }

    @Test
    fun `regras da meta`() {
        invalid("goal.target", "goal.target.positive") { quantity("0", GoalMode.REACH) }
        invalid("goal.target", "goal.target.positive") { quantity("0", GoalMode.AT_MOST) }
        invalid("goal.target", "goal.target.negative") { quantity("-1", GoalMode.ANY_AMOUNT) }
        invalid("goal.increment", "goal.increment.positive") { quantity("8", increment = "0") }
        invalid("goal.unit", "goal.unit.length") { Goal(n("8"), "x".repeat(21), n("1"), GoalMode.REACH) }
        assertEquals(n("0"), quantity("0", GoalMode.ANY_AMOUNT).target)
    }

    @Test
    fun `valores com mais de 3 casas ou grandes demais sao invalidos`() {
        invalid("goal.target", "amount.format") { quantity("0.0004") }
        invalid("goal.increment", "amount.format") { quantity("8", increment = "0.0001") }
        invalid("goal.target", "amount.format") { quantity("1000000000") }
        assertEquals(n("0.125"), quantity("0.125").target)
    }

    @Test
    fun `descricao com mais de 500 caracteres e recusada`() {
        invalid("description", ErrorCode.HABIT_DESCRIPTION_LENGTH) { habit(description = "x".repeat(501)) }
        assertEquals(500, habit(description = "x".repeat(500)).description.length)
    }

    @Test
    fun `allowExtra so em quantidade com meta ou limite`() {
        invalid("allowExtra", ErrorCode.HABIT_ALLOW_EXTRA_MODE) { habit(allowExtra = true) }
        invalid("allowExtra", ErrorCode.HABIT_ALLOW_EXTRA_MODE) {
            habit(kind = HabitKind.QUANTITATIVE, goal = quantity("0", GoalMode.ANY_AMOUNT), allowExtra = true)
        }
        assertEquals(true, habit(kind = HabitKind.QUANTITATIVE, goal = quantity("3", GoalMode.AT_MOST), allowExtra = true).allowExtra)
        assertEquals(true, habit(kind = HabitKind.QUANTITATIVE, goal = quantity("8"), allowExtra = true).allowExtra)
    }

    @Test
    fun `NEGATIVE ignora a meta recebida`() {
        val h = habit(kind = HabitKind.NEGATIVE, goal = quantity("8"))
        assertEquals(Goal.SINGLE, h.goal)
    }

    @Test
    fun `checklist so em POSITIVE com 1 a 20 etapas e required valido`() {
        invalid("checklist", "habit.checklist.kind") {
            habit(kind = HabitKind.QUANTITATIVE, goal = quantity("8"), checklist = checklist(2))
        }
        invalid("checklist.steps", "checklist.steps.count") { checklist(0) }
        invalid("checklist.steps", "checklist.steps.count") { checklist(21) }
        invalid("checklist.required", "checklist.required.range") { checklist(3, required = 0) }
        invalid("checklist.required", "checklist.required.range") { checklist(3, required = 4) }
        invalid("checklist.steps", "checklist.step.title") { Substep(SubstepId("a"), " ") }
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

    private fun at(hhmm: String, minutes: Int? = null) = TimeSlot(LocalTime.parse(hhmm), minutes)

    @Test
    fun `horarios acima de 6 sao invalidos`() {
        val seven = (1..7).map { at("0$it:00") }
        invalid("times", ErrorCode.HABIT_TIMES_COUNT) { habit(times = seven) }
        assertEquals(6, habit(times = seven.take(6)).times.size)
    }

    @Test
    fun `horario repetido e invalido`() {
        invalid("times", ErrorCode.HABIT_TIMES_DUPLICATE) { habit(times = listOf(at("10:00"), at("10:00", 30))) }
    }

    @Test
    fun `checklist nao aceita horarios no habito`() {
        invalid("times", ErrorCode.HABIT_TIMES_CHECKLIST) { habit(checklist = checklist(2), times = listOf(at("10:00"))) }
    }

    @Test
    fun `duracao fora de 1 a 1440 e invalida`() {
        invalid("times[1].durationMinutes", ErrorCode.TIME_DURATION_RANGE) { habit(times = listOf(at("08:00"), at("10:00", 0))) }
        invalid("times[1].durationMinutes", ErrorCode.TIME_DURATION_RANGE) { habit(times = listOf(at("08:00"), at("10:00", 1441))) }
        habit(times = listOf(at("08:00", 1440), at("10:00", null)))
    }

    @Test
    fun `horarios ficam em ordem de inicio`() {
        val h = habit(times = listOf(at("22:00"), at("10:00")))
        assertEquals(listOf(LocalTime.of(10, 0), LocalTime.of(22, 0)), h.times.map { it.start })
    }

    @Test
    fun `fim passa da meia-noite`() {
        assertEquals(LocalTime.of(0, 30), at("23:30", 60).end)
        assertEquals(null, at("23:30").end)
    }

    @Test
    fun `inicio perde segundos e nanos`() {
        assertEquals(LocalTime.of(9, 5), TimeSlot(LocalTime.of(9, 5, 42, 7)).start)
    }

    @Test
    fun `etapa com duracao invalida aponta o indice`() {
        val steps = listOf(
            Substep(SubstepId("a"), "A"),
            Substep(SubstepId("b"), "B", at("09:00", 15)),
            Substep(SubstepId("c"), "C", at("10:00", 0)),
        )
        invalid("checklist.steps[2].time.durationMinutes", ErrorCode.TIME_DURATION_RANGE) { Checklist(steps, null) }
    }
}
