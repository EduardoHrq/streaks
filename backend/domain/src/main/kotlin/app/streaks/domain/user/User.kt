package app.streaks.domain.user

import app.streaks.domain.shared.UserId
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

data class User(
    val id: UserId,
    val email: String,
    val passwordHash: String,
    val timezone: ZoneId,
    val weekStart: DayOfWeek,
) {
    /** "Hoje" no fuso do usuário. */
    fun today(clock: Clock): LocalDate = LocalDate.now(clock.withZone(timezone))
}
