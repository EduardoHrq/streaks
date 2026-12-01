package app.streaks.adapter.web.common

import app.streaks.domain.shared.DomainError
import app.streaks.domain.shared.ErrorCode
import app.streaks.domain.shared.HabitId
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeParseException
import java.util.UUID

internal inline fun <reified E : Enum<E>> enumOf(field: String, value: String?): E =
    enumValues<E>().firstOrNull { it.name == value } ?: throw DomainError.Invalid(field, ErrorCode.REQUEST_UNKNOWN_VALUE, "unknown value '$value'")

internal fun parseHabitId(raw: String): HabitId =
    try { HabitId(UUID.fromString(raw)) } catch (e: IllegalArgumentException) { throw DomainError.NotFound("habit") }

internal fun parseDate(field: String, raw: String?): LocalDate =
    try {
        LocalDate.parse(raw ?: throw DomainError.Invalid(field, ErrorCode.REQUEST_REQUIRED, "required"))
            .also { if (it.year !in 1..9999) throw DateTimeParseException("year out of range", raw, 0) }
    } catch (e: DateTimeParseException) { throw DomainError.Invalid(field, ErrorCode.REQUEST_DATE_FORMAT, "expected yyyy-MM-dd") }

private val TIME_RAW = Regex("""^\d{2}:\d{2}$""")

internal fun parseTime(field: String, raw: String): LocalTime =
    try {
        if (!TIME_RAW.matches(raw)) throw DateTimeParseException("bad time", raw, 0)
        LocalTime.parse(raw)
    } catch (e: DateTimeParseException) { throw DomainError.Invalid(field, ErrorCode.REQUEST_TIME_FORMAT, "expected HH:mm") }
