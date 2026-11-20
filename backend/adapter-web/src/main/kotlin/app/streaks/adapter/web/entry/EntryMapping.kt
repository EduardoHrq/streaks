package app.streaks.adapter.web.entry

import app.streaks.adapter.web.habit.toDto
import app.streaks.adapter.web.today.toDto
import app.streaks.adapter.web.user.toDto
import app.streaks.application.entry.DayView
import app.streaks.domain.habit.canIncrement
import app.streaks.domain.history.currentStreak
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.UUID

fun DayView.toDto() = DayViewDto(habitId.value.toString(), cell.toDto(), currentStreak, canIncrement)
