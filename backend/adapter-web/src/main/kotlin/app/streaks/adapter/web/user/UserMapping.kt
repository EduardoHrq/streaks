package app.streaks.adapter.web.user

import app.streaks.adapter.web.entry.toDto
import app.streaks.adapter.web.habit.toDto
import app.streaks.adapter.web.today.toDto
import app.streaks.domain.user.User
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.UUID

fun User.toDto() = MeDto(id.value.toString(), email, timezone.id, weekStart)
