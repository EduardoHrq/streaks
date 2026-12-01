package app.streaks.adapter.web.today

import app.streaks.adapter.web.entry.toDto
import app.streaks.adapter.web.habit.TIME_FORMAT
import app.streaks.adapter.web.habit.toDto
import app.streaks.adapter.web.user.toDto
import app.streaks.application.today.TodayView
import app.streaks.domain.habit.canIncrement
import app.streaks.domain.history.AgendaRow
import app.streaks.domain.history.AgendaSection
import app.streaks.domain.history.DayCell
import app.streaks.domain.history.HabitStats
import app.streaks.domain.history.Totals
import app.streaks.domain.history.currentStreak
import app.streaks.domain.history.longestStreak
import app.streaks.domain.history.strength
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.UUID

fun DayCell.toDto() = DayCellDto(date, state.name, progress?.laps, progress?.fraction, value, steps.map { it.value })

fun TodayView.toDto() = TodayDto(
    date,
    items.map { TodayItemDto(it.habit.toDto(), it.cell.toDto(), it.due, it.currentStreak, it.week.map { c -> c.toDto() }, it.canIncrement) },
    sections.map { it.toDto() },
    WeekSummaryDto(weekSummary.days.map { DayProgressDto(it.date, it.progress) }, weekSummary.progress),
)

private fun AgendaRow.toDto() = AgendaRowDto(
    habitId.value.toString(),
    stepId?.value?.toString(),
    slot?.start?.format(TIME_FORMAT),
    slot?.durationMinutes,
    slot?.end?.format(TIME_FORMAT),
    stepDone,
)

private fun AgendaSection.toDto() = AgendaSectionDto(kind.name, start?.format(TIME_FORMAT), rows.map { it.toDto() })

fun Totals.toDto() = TotalsDto(doneDays, dueDays, amount, rate)

fun HabitStats.toDto() = StatsDto(currentStreak, longestStreak, strength, totalDoneDays, totalAmount, last30.toDto(), startedAt)
