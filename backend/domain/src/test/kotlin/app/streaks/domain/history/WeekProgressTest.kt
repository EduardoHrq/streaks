package app.streaks.domain.history

import app.streaks.domain.entry.Entry
import app.streaks.domain.habit.GoalMode
import app.streaks.domain.habit.HabitKind
import app.streaks.domain.habit.Schedule
import app.streaks.domain.habit.TODAY
import app.streaks.domain.habit.d
import app.streaks.domain.habit.done
import app.streaks.domain.habit.habit
import app.streaks.domain.habit.history
import app.streaks.domain.habit.n
import app.streaks.domain.habit.quantity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WeekProgressTest {
    private val week = (16..22).map { d("2026-11-%02d".format(it)) }

    private fun progressOf(vararg histories: HabitHistory) = weekProgress(histories.toList(), week, TODAY)

    private fun WeekProgress.daysProgress() = days.map { it.progress }

    @Test
    fun `sim-nao diario soma por dia e na semana`() {
        val result = progressOf(history(habit(), done("2026-11-16", "2026-11-17")))
        assertEquals(week, result.days.map { it.date })
        assertEquals(listOf(1.0, 1.0, 0.0, 0.0, null, null, null), result.daysProgress())
        assertEquals(0.5, result.progress)
    }

    @Test
    fun `quantidade parcial vale a fracao`() {
        val water = habit(kind = HabitKind.QUANTITATIVE, goal = quantity("2000"))
        val result = progressOf(history(water, listOf(Entry(TODAY, n("750")))))
        assertEquals(0.375, result.days[3].progress)
    }

    @Test
    fun `evitar limpo hoje vale 1 e recaida vale 0`() {
        val avoid = habit(kind = HabitKind.NEGATIVE)
        val result = progressOf(history(avoid, done("2026-11-17")))
        assertEquals(0.0, result.days[1].progress)
        assertEquals(1.0, result.days[3].progress)
    }

    @Test
    fun `no maximo hoje dentro do limite vale 1 e sem registro vale 0`() {
        val limit = habit(kind = HabitKind.QUANTITATIVE, goal = quantity("3", GoalMode.AT_MOST))
        val within = history(limit, listOf(Entry(TODAY, n("2"))))
        assertEquals(1.0, within.progressValueOn(TODAY))
        assertEquals(1.0, progressOf(within).days[3].progress)
        val empty = history(limit)
        assertEquals(0.0, empty.progressValueOn(TODAY))
        assertEquals(0.0, progressOf(empty).days[3].progress)
    }

    @Test
    fun `semanal so conta onde foi feito`() {
        val weekly = history(habit(schedule = Schedule.TimesPerWeek(3)), done("2026-11-16"))
        val daily = history(habit())
        val result = progressOf(daily, weekly)
        assertEquals(listOf(0.5, 0.0, 0.0, 0.0, null, null, null), result.daysProgress())
        assertEquals(1.0 / 5, result.progress)
        assertNull(weekly.progressValueOn(d("2026-11-17")))
        assertNull(weekly.progressValueOn(TODAY))
    }

    @Test
    fun `antes do inicio fica fora`() {
        val result = progressOf(history(habit(createdOn = d("2026-11-18")), done("2026-11-18")))
        assertEquals(listOf(null, null, 1.0, 0.0, null, null, null), result.daysProgress())
        assertEquals(0.5, result.progress)
    }

    @Test
    fun `semana sem nada devido e nula`() {
        val none = progressOf()
        assertEquals(List(7) { null }, none.daysProgress())
        assertNull(none.progress)
        val future = progressOf(history(habit(createdOn = d("2026-11-20"))))
        assertEquals(List(7) { null }, future.daysProgress())
        assertNull(future.progress)
    }
}
