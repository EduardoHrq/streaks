package app.streaks.adapter.web.error

import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDate
import org.eclipse.microprofile.openapi.annotations.media.Schema

data class ErrorDto(val error: String, val code: String, val field: String? = null, val message: String)
