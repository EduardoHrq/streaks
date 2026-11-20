package app.streaks.adapter.web.user

import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDate
import org.eclipse.microprofile.openapi.annotations.media.Schema

data class LoginRequest(val email: String, val password: String)

data class MeDto(val id: String, val email: String, val timezone: String, val weekStart: DayOfWeek)

data class SettingsRequest(val timezone: String? = null, val weekStart: DayOfWeek? = null)
