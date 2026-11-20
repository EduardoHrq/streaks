package app.streaks.application.user

import app.streaks.application.port.PasswordHasher
import app.streaks.application.port.TokenIssuer
import app.streaks.application.port.UserRepository
import app.streaks.domain.habit.DomainError
import app.streaks.domain.habit.ErrorCode
import app.streaks.domain.habit.UserId
import app.streaks.domain.user.User
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.ZoneId
import java.util.UUID

class Login(private val users: UserRepository, private val hasher: PasswordHasher, private val tokens: TokenIssuer) {
    /** Mesmo erro para e-mail inexistente e senha errada, para não revelar quais contas existem. */
    operator fun invoke(email: String, password: String): String {
        val user = users.findByEmail(email.trim().lowercase()) ?: throw DomainError.Unauthorized
        if (!hasher.matches(password, user.passwordHash)) throw DomainError.Unauthorized
        return tokens.issue(user.id)
    }
}

class GetMe(private val users: UserRepository) {
    operator fun invoke(id: UserId): User = users.find(id) ?: throw DomainError.Unauthorized
}

class UpdateSettings(private val users: UserRepository) {
    operator fun invoke(id: UserId, timezone: String?, weekStart: DayOfWeek?): User {
        val user = users.find(id) ?: throw DomainError.Unauthorized
        val zone = timezone?.let {
            try { ZoneId.of(it) } catch (e: DateTimeException) { throw DomainError.Invalid("timezone", ErrorCode.SETTINGS_TIMEZONE_UNKNOWN, "unknown zone") }
        }
        if (weekStart != null && weekStart !in ALLOWED_WEEK_STARTS) {
            throw DomainError.Invalid("weekStart", ErrorCode.SETTINGS_WEEK_START_INVALID, "must be MONDAY, SATURDAY or SUNDAY")
        }
        val updated = user.copy(timezone = zone ?: user.timezone, weekStart = weekStart ?: user.weekStart)
        if (updated != user) users.update(updated)
        return updated
    }

    companion object {
        val ALLOWED_WEEK_STARTS = setOf(DayOfWeek.MONDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
    }
}

class EnsureInitialUser(private val users: UserRepository, private val hasher: PasswordHasher) {
    operator fun invoke(email: String?, password: String?) {
        if (email.isNullOrBlank() || password.isNullOrBlank() || users.count() > 0) return
        if (password.length < MIN_PASSWORD) throw DomainError.Invalid("password", ErrorCode.USER_PASSWORD_LENGTH, "must have at least $MIN_PASSWORD chars")
        users.insert(
            User(
                id = UserId(UUID.randomUUID()),
                email = email.trim().lowercase(),
                passwordHash = hasher.hash(password),
                timezone = ZoneId.of("America/Sao_Paulo"),
                weekStart = DayOfWeek.MONDAY,
            ),
        )
    }

    companion object {
        const val MIN_PASSWORD = 12
    }
}
