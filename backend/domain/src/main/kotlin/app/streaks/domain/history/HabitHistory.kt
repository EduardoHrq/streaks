package app.streaks.domain.history

import app.streaks.domain.entry.Entry
import app.streaks.domain.entry.Progress
import app.streaks.domain.habit.GoalMode
import app.streaks.domain.habit.Habit
import app.streaks.domain.habit.HabitKind
import app.streaks.domain.habit.Schedule
import app.streaks.domain.habit.ScheduleUnit
import app.streaks.domain.habit.isDailyLimit
import app.streaks.domain.habit.isDoneEntry
import app.streaks.domain.habit.isScheduledOn
import app.streaks.domain.habit.limitUsed
import app.streaks.domain.habit.progressOf
import app.streaks.domain.shared.SubstepId
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/** Um hábito com seus registros, avaliado a partir de [today] (no fuso do usuário). */
class HabitHistory(
    val habit: Habit,
    entries: Collection<Entry>,
    val weekStart: DayOfWeek,
    val today: LocalDate,
    val neutral: NeutralDayPolicy = NeutralDayPolicy.NONE,
    /** Registros anteriores a esta data não foram carregados (null = histórico completo). */
    val loadedFrom: LocalDate? = null,
    /** O primeiro registro do hábito, mesmo que esteja fora do que foi carregado. */
    firstEntry: LocalDate? = null,
) {
    private val byDay: Map<LocalDate, Entry> = entries.associateBy { it.day }

    /** Dias feitos (não NEGATIVE), ordenados, até hoje. */
    internal val doneDays: List<LocalDate> =
        if (habit.kind == HabitKind.NEGATIVE) emptyList()
        else byDay.values.filter { !it.day.isAfter(today) && habit.isDoneEntry(it) }.map { it.day }.sorted()

    val startedAt: LocalDate = listOfNotNull(byDay.keys.minOrNull(), firstEntry, habit.createdOn).min()

    /** Se [day] cai antes do que foi carregado: o que aconteceu nele é desconhecido. */
    internal fun isUnknown(day: LocalDate): Boolean = loadedFrom != null && day.isBefore(loadedFrom)

    private val periodCounts: Map<Any, Int> by lazy { doneDays.groupingBy { periodOf(it) }.eachCount() }

    fun entryOn(day: LocalDate): Entry? = byDay[day]

    fun isNeutral(day: LocalDate): Boolean = neutral.isNeutral(day)

    fun lastDoneBefore(day: LocalDate): LocalDate? {
        var low = 0
        var high = doneDays.size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (doneDays[mid] < day) low = mid + 1 else high = mid
        }
        return if (low == 0) null else doneDays[low - 1]
    }

    fun isScheduled(day: LocalDate): Boolean = habit.schedule.isScheduledOn(day, ::lastDoneBefore)

    fun isCompletedOn(day: LocalDate): Boolean {
        if (day.isAfter(today) || day.isBefore(startedAt)) return false
        if (day == today && habit.isDailyLimit()) return false
        val entry = byDay[day]
        return if (habit.kind == HabitKind.NEGATIVE) entry == null else entry != null && habit.isDoneEntry(entry)
    }

    internal fun periodOf(day: LocalDate): Any = when (habit.schedule) {
        is Schedule.TimesPerMonth -> YearMonth.from(day)
        else -> day.with(TemporalAdjusters.previousOrSame(weekStart))
    }

    internal fun periodTimes(): Int? = when (val s = habit.schedule) {
        is Schedule.TimesPerWeek -> s.times
        is Schedule.TimesPerMonth -> s.times
        else -> null
    }

    internal fun doneInPeriod(day: LocalDate): Int = periodCounts[periodOf(day)] ?: 0

    fun isCoveredOn(day: LocalDate): Boolean {
        if (day.isAfter(today) || day.isBefore(startedAt) || isNeutral(day) || isCompletedOn(day)) return false
        if (habit.kind == HabitKind.NEGATIVE) return false
        periodTimes()?.let { return doneInPeriod(day) >= it }
        val s = habit.schedule as? Schedule.EveryN ?: return false
        if (s.fromLastDone || (s.unit == ScheduleUnit.DAYS && s.every <= 1)) return false
        val span = when (s.unit) {
            ScheduleUnit.DAYS -> s.every
            ScheduleUnit.WEEKS -> 7 * s.every
            ScheduleUnit.MONTHS -> 31 * s.every
        }
        val scheduledDay = isScheduled(day)
        var cursor = day.minusDays(1)
        repeat(minOf(span - 1, MAX_LOOKBACK)) {
            if (cursor.isBefore(startedAt)) return false
            // Num dia devido, o dia devido anterior encerra a busca: o feito dele não vale por este.
            if (scheduledDay && isScheduled(cursor)) return false
            if (isCompletedOn(cursor)) return true
            if (isScheduled(cursor)) return false
            cursor = cursor.minusDays(1)
        }
        return false
    }

    fun cell(day: LocalDate): DayCell {
        val entry = byDay[day]
        fun of(state: DayState, progress: Progress? = null) = DayCell(day, state, progress, entry?.value, currentSteps(entry))
        if (day.isAfter(today)) return of(DayState.FUTURE)
        if (day.isBefore(startedAt)) return of(DayState.BEFORE_START)
        if (habit.kind == HabitKind.NEGATIVE) return of(if (entry != null) DayState.RELAPSE else DayState.DONE)
        val progress = habit.progressOf(entry)
        if (isCompletedOn(day)) return of(DayState.DONE, progress)
        if (isNeutral(day)) return of(DayState.OFF)
        if (isCoveredOn(day)) return of(DayState.COVERED)
        if (periodTimes() != null && entry == null) {
            return of(if (day == today) DayState.TODAY_PENDING else DayState.OFF)
        }
        if (!isScheduled(day) && entry == null) return of(DayState.OFF)
        if (entry != null && habit.goal.mode != GoalMode.AT_MOST && hasAnyProgress(entry)) {
            return of(DayState.PARTIAL, progress)
        }
        if (day == today && entry != null && habit.isDailyLimit() && habit.isDoneEntry(entry)) {
            return of(DayState.PARTIAL, habit.limitUsed(entry))
        }
        return of(if (day == today) DayState.TODAY_PENDING else DayState.MISSED, progress)
    }

    /** Ids de etapas que ainda estão no checklist: um registro pode guardar etapas já apagadas. */
    private val currentStepIds: Set<SubstepId> = habit.checklist?.steps.orEmpty().map { it.id }.toSet()

    private fun currentSteps(entry: Entry?): Set<SubstepId> =
        entry?.steps.orEmpty().filterTo(mutableSetOf()) { it in currentStepIds }

    private fun hasAnyProgress(entry: Entry): Boolean =
        entry.value.signum() > 0 || entry.steps.isNotEmpty()

    fun cells(from: LocalDate, to: LocalDate): List<DayCell> =
        generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.map(::cell).toList()

    /** Dias feitos no período de [day], antes de [day]. Como [doneDays] só vai até hoje, no futuro isso é a projeção. */
    internal fun doneInPeriodBefore(day: LocalDate): Int {
        val period = periodOf(day)
        return doneDays.count { it < day && periodOf(it) == period }
    }

    /**
     * Se o hábito é devido em [day]. No passado, olha só os registros até [day]; no futuro, projeta com os
     * registros até hoje, supondo que nada mais será feito.
     */
    fun isDueOn(day: LocalDate): Boolean {
        if (isNeutral(day)) return false
        if (day.isBefore(startedAt)) return false
        if (habit.kind == HabitKind.NEGATIVE) return true
        periodTimes()?.let { return doneInPeriodBefore(day) < it || (!day.isAfter(today) && byDay.containsKey(day)) }
        return isScheduled(day)
    }

    fun isDueToday(): Boolean = isDueOn(today)

    companion object {
        internal const val MAX_LOOKBACK = 400
    }
}
