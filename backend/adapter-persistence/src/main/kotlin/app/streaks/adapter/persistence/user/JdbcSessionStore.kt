package app.streaks.adapter.persistence.user

import app.streaks.adapter.persistence.jdbc.query
import app.streaks.adapter.persistence.jdbc.update
import app.streaks.application.user.SessionStore
import app.streaks.domain.shared.SessionId
import app.streaks.domain.shared.UserId
import jakarta.enterprise.context.ApplicationScoped
import jakarta.transaction.Transactional
import java.sql.SQLTransientException
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID
import javax.sql.DataSource
import org.eclipse.microprofile.faulttolerance.Retry
import org.eclipse.microprofile.faulttolerance.Timeout

/** Toda operação filtra pelo dono: a sessão de outro usuário não é lida, estendida nem encerrada. */
@ApplicationScoped
@Transactional
@Timeout(2000)
class JdbcSessionStore(private val ds: DataSource) : SessionStore {

    override fun create(user: UserId, expiresAt: Instant): SessionId {
        // Aproveita o login para tirar as sessões vencidas deste usuário.
        ds.update("DELETE FROM sessions WHERE user_id = ? AND expires_at <= now()", user.value)
        val id = UUID.randomUUID()
        ds.update("INSERT INTO sessions (id, user_id, expires_at) VALUES (?, ?, ?)", id, user.value, expiresAt.utc())
        return SessionId(id)
    }

    // Leitura sem transação própria (junta-se a uma que já exista).
    @Transactional(Transactional.TxType.SUPPORTS)
    @Retry(maxRetries = 2, delay = 100, retryOn = [SQLTransientException::class])
    override fun isActive(user: UserId, session: SessionId, now: Instant): Boolean =
        ds.query("SELECT 1 FROM sessions WHERE id = ? AND user_id = ? AND expires_at > ?", session.value, user.value, now.utc()) { true }
            .isNotEmpty()

    override fun extend(user: UserId, session: SessionId, now: Instant, expiresAt: Instant): Boolean =
        ds.update(
            "UPDATE sessions SET expires_at = ? WHERE id = ? AND user_id = ? AND expires_at > ?",
            expiresAt.utc(), session.value, user.value, now.utc(),
        ) > 0

    override fun revoke(user: UserId, session: SessionId) {
        ds.update("DELETE FROM sessions WHERE id = ? AND user_id = ?", session.value, user.value)
    }

    override fun revokeAll(user: UserId) {
        ds.update("DELETE FROM sessions WHERE user_id = ?", user.value)
    }
}

internal fun Instant.utc(): OffsetDateTime = atOffset(ZoneOffset.UTC)
