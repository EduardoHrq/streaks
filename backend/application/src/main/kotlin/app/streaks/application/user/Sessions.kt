package app.streaks.application.user

import app.streaks.domain.shared.SessionId
import app.streaks.domain.shared.UserId
import java.time.Clock
import java.time.Duration
import java.time.Instant

/** Quanto dura uma sessão (renovada enquanto o app é usado) e quantas senhas erradas um e-mail aguenta. */
object SessionPolicy {
    val TTL: Duration = Duration.ofHours(12)
    const val MAX_FAILURES = 5
    val FAILURE_WINDOW: Duration = Duration.ofMinutes(15)
}

/** Sessões abertas, uma por login (aparelho). O token só vale enquanto a sessão dele existir e não vencer. */
interface SessionStore {
    fun create(user: UserId, expiresAt: Instant): SessionId
    fun isActive(user: UserId, session: SessionId, now: Instant): Boolean
    /** Estende uma sessão ativa; false se ela já foi encerrada ou venceu. */
    fun extend(user: UserId, session: SessionId, now: Instant, expiresAt: Instant): Boolean
    fun revoke(user: UserId, session: SessionId)
    fun revokeAll(user: UserId)
}

/** Senhas erradas por e-mail (normalizado), exista a conta ou não. */
interface LoginFailures {
    fun countSince(email: String, since: Instant): Int
    fun record(email: String, at: Instant)
    fun clear(email: String)
}

class CheckSession(private val sessions: SessionStore, private val clock: Clock) {
    operator fun invoke(user: UserId, session: SessionId): Boolean = sessions.isActive(user, session, clock.instant())
}

/** Token novo da mesma sessão, com o prazo estendido; null se a sessão já não vale. */
class RenewSession(private val sessions: SessionStore, private val tokens: TokenIssuer, private val clock: Clock) {
    operator fun invoke(user: UserId, session: SessionId): String? {
        val now = clock.instant()
        return if (sessions.extend(user, session, now, now.plus(SessionPolicy.TTL))) tokens.issue(user, session) else null
    }
}

class Logout(private val sessions: SessionStore) {
    operator fun invoke(user: UserId, session: SessionId) = sessions.revoke(user, session)
}

class LogoutEverywhere(private val sessions: SessionStore) {
    operator fun invoke(user: UserId) = sessions.revokeAll(user)
}
