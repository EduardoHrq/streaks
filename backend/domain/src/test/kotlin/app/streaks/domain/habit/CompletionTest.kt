package app.streaks.domain.habit

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CompletionTest {
    private val day = d("2026-11-18")
    private fun entry(value: String, vararg steps: String) =
        Entry(day, n(value), steps.map { SubstepId(it) }.toSet())

    @Test
    fun `POSITIVE com meta 1`() {
        assertTrue(habit().isDoneEntry(entry("1")))
    }

    @Test
    fun `QUANTITATIVE REACH meta 8`() {
        val h = habit(kind = HabitKind.QUANTITATIVE, goal = quantity("8"))
        assertFalse(h.isDoneEntry(entry("7.5")))
        assertEquals(Progress(0, 0.9375), h.progressOf(entry("7.5")))
        assertTrue(h.isDoneEntry(entry("8")))
        assertEquals(Progress(1, 0.0), h.progressOf(entry("8")))
        assertEquals(Progress(2, 0.5), h.progressOf(entry("20")))
    }

    @Test
    fun `ANY_AMOUNT meta 8`() {
        val h = habit(kind = HabitKind.QUANTITATIVE, goal = quantity("8", GoalMode.ANY_AMOUNT))
        assertTrue(h.isDoneEntry(entry("0.5")))
        assertEquals(Progress(1, 0.0), h.progressOf(entry("0.5")))
    }

    @Test
    fun `AT_MOST meta 2`() {
        val h = habit(kind = HabitKind.QUANTITATIVE, goal = quantity("2", GoalMode.AT_MOST))
        assertTrue(h.isDoneEntry(entry("1")))
        assertTrue(h.isDoneEntry(entry("2")))
        assertEquals(Progress(1, 0.0), h.progressOf(entry("2")))
        assertFalse(h.isDoneEntry(entry("3")))
        assertEquals(Progress(0, 1.0), h.progressOf(entry("3")))
        assertFalse(h.isDoneEntry(entry("0")))
        assertEquals(Progress(0, 0.0), h.progressOf(entry("0")))
    }

    @Test
    fun `checklist todas ou N`() {
        val all = habit(checklist = checklist(3))
        assertFalse(all.isDoneEntry(entry("0", "s1", "s2")))
        assertTrue(all.isDoneEntry(entry("0", "s1", "s2", "s3")))
        assertEquals(Progress(0, 2.0 / 3), all.progressOf(entry("0", "s1", "s2")))
        val two = habit(checklist = checklist(3, required = 2))
        assertTrue(two.isDoneEntry(entry("0", "s1", "s3")))
        assertEquals(Progress(1, 0.0), two.progressOf(entry("0", "s1", "s3")))
    }

    @Test
    fun `sem registro nao ha progresso`() {
        assertEquals(Progress(0, 0.0), habit().progressOf(null))
    }

    @Test
    fun `historico de meta avalia cada dia pela meta vigente`() {
        val h = habit(kind = HabitKind.QUANTITATIVE, goal = quantity("8")).changeTarget(n("10"), d("2026-11-10"))
        assertEquals(n("8"), h.targetOn(d("2026-11-09")))
        assertEquals(n("10"), h.targetOn(d("2026-11-12")))
        assertTrue(h.isDoneEntry(Entry(d("2026-11-09"), n("9"))))
        assertFalse(h.isDoneEntry(Entry(d("2026-11-12"), n("9"))))
    }
}
