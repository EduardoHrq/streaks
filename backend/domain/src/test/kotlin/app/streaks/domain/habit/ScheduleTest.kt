package app.streaks.domain.habit

import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScheduleTest {
    private val noneDone: (LocalDate) -> LocalDate? = { null }
    private fun Schedule.on(iso: String, last: (LocalDate) -> LocalDate? = noneDone) = isScheduledOn(d(iso), last)

    @Test
    fun `diario e por periodo valem todo dia`() {
        listOf(Schedule.Daily, Schedule.TimesPerWeek(3), Schedule.TimesPerMonth(10)).forEach {
            assertTrue(it.on("2026-11-03"))
        }
    }

    @Test
    fun `dias da semana`() {
        val s = Schedule.Weekdays(setOf(MONDAY, WEDNESDAY, FRIDAY))
        assertTrue(s.on("2026-11-02"))
        assertFalse(s.on("2026-11-03"))
    }

    @Test
    fun `a cada 3 dias`() {
        val s = Schedule.EveryN(3, ScheduleUnit.DAYS, d("2026-11-01"))
        assertTrue(s.on("2026-11-01"))
        assertTrue(s.on("2026-11-04"))
        assertFalse(s.on("2026-11-05"))
        assertFalse(s.on("2026-10-29"))
    }

    @Test
    fun `a cada 2 semanas`() {
        val s = Schedule.EveryN(2, ScheduleUnit.WEEKS, d("2026-11-02"))
        assertTrue(s.on("2026-11-16"))
        assertFalse(s.on("2026-11-09"))
    }

    @Test
    fun `mensal no dia 31 cai no ultimo dia do mes`() {
        val s = Schedule.EveryN(1, ScheduleUnit.MONTHS, d("2026-01-31"))
        assertTrue(s.on("2026-02-28"))
        assertFalse(s.on("2026-02-27"))
        assertTrue(s.on("2026-03-31"))
    }

    @Test
    fun `mensal na primeira segunda`() {
        val s = Schedule.EveryN(1, ScheduleUnit.MONTHS, d("2026-11-02"), monthWeekday = true)
        assertTrue(s.on("2026-12-07"))
        assertFalse(s.on("2026-12-14"))
    }

    @Test
    fun `mensal na ultima segunda`() {
        val s = Schedule.EveryN(1, ScheduleUnit.MONTHS, d("2026-11-30"), monthWeekday = true)
        assertTrue(s.on("2026-12-28"))
        assertFalse(s.on("2026-12-21"))
    }

    @Test
    fun `a cada 3 dias a partir da ultima vez`() {
        val s = Schedule.EveryN(3, ScheduleUnit.DAYS, d("2026-11-01"), fromLastDone = true)
        val doneOn2: (LocalDate) -> LocalDate? = { day -> if (day > d("2026-11-02")) d("2026-11-02") else null }
        assertFalse(s.on("2026-11-03", doneOn2))
        assertFalse(s.on("2026-11-04", doneOn2))
        assertTrue(s.on("2026-11-05", doneOn2))
        assertTrue(s.on("2026-11-01"))
        assertTrue(s.on("2026-11-02"))
        assertFalse(s.on("2026-10-31"))
    }

    @Test
    fun `quantos dias para tras cada agenda olha`() {
        assertEquals(1, Schedule.Daily.lookbackDays())
        assertEquals(7, Schedule.Weekdays(setOf(java.time.DayOfWeek.MONDAY)).lookbackDays())
        assertEquals(31, Schedule.TimesPerMonth(3).lookbackDays())
        assertEquals(14, Schedule.EveryN(2, ScheduleUnit.WEEKS, d("2026-01-01")).lookbackDays())
        assertEquals(744, Schedule.EveryN(24, ScheduleUnit.MONTHS, d("2026-01-01")).lookbackDays())
    }
}
