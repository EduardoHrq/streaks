package app.streaks.application.user

import app.streaks.domain.shared.DomainError
import app.streaks.domain.shared.ErrorCode
import app.streaks.domain.shared.UserId
import app.streaks.domain.user.User
import java.time.Clock
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.ZoneId
import java.util.UUID

/**
 * Entrar abre uma sessão. Para não revelar quais e-mails têm conta, e-mail inexistente e senha errada dão o
 * mesmo erro, no mesmo tempo (o bcrypt roda contra um hash falso) e contam igual para o bloqueio.
 * Depois de [SessionPolicy.MAX_FAILURES] erros na janela, o e-mail fica bloqueado sem nem comparar a senha.
 */
class Login(
    private val users: UserRepository,
    private val hasher: PasswordHasher,
    private val tokens: TokenIssuer,
    private val sessions: SessionStore,
    private val failures: LoginFailures,
    private val clock: Clock,
) {
    private val dummyHash by lazy { hasher.hash("streaks-hash-de-tempo-constante") }

    operator fun invoke(email: String, password: String): String {
        val normalized = email.trim().lowercase()
        val now = clock.instant()
        if (failures.countSince(normalized, now.minus(SessionPolicy.FAILURE_WINDOW)) >= SessionPolicy.MAX_FAILURES) {
            throw DomainError.TooManyAttempts(SessionPolicy.FAILURE_WINDOW.seconds)
        }
        val user = users.findByEmail(normalized)
        val matches = hasher.matches(password, user?.passwordHash ?: dummyHash)
        if (user == null || !matches) {
            failures.record(normalized, now)
            throw DomainError.Unauthorized
        }
        failures.clear(normalized)
        return tokens.issue(user.id, sessions.create(user.id, now.plus(SessionPolicy.TTL)))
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
    /** Devolve true se criou o usuário. */
    operator fun invoke(email: String?, password: String?): Boolean {
        if (email.isNullOrBlank() || password.isNullOrBlank() || users.count() > 0) return false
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
        return true
    }

    companion object {
        const val MIN_PASSWORD = 12
    }
}
