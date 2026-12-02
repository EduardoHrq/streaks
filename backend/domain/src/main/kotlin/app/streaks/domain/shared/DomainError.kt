package app.streaks.domain.shared

import java.time.LocalDate

sealed class DomainError(message: String) : RuntimeException(message) {
    class Invalid(val field: String, val code: String, val reason: String) : DomainError("$field: $reason")
    class NotFound(val what: String) : DomainError("$what not found")
    class Conflict(val reason: String) : DomainError(reason)
    class FutureDate(val date: LocalDate) : DomainError("$date is in the future")
    class TooManyAttempts(val retryAfterSeconds: Long) : DomainError("too many attempts, retry in ${retryAfterSeconds}s")
    data object Unauthorized : DomainError("unauthorized") {
        private fun readResolve(): Any = Unauthorized
    }
}

internal fun check(condition: Boolean, field: String, code: String, reason: () -> String) {
    if (!condition) throw DomainError.Invalid(field, code, reason())
}
