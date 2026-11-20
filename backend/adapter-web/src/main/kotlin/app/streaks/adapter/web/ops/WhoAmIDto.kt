package app.streaks.adapter.web.ops

import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDate
import org.eclipse.microprofile.openapi.annotations.media.Schema

data class WhoAmIDto(val pod: String, val version: String)
