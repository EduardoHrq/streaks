package app.streaks.adapter.persistence.idempotency

import app.streaks.adapter.persistence.jdbc.update
import app.streaks.application.entry.IdempotencyStore
import app.streaks.domain.shared.UserId
import jakarta.enterprise.context.ApplicationScoped
import jakarta.transaction.Transactional
import javax.sql.DataSource
import org.eclipse.microprofile.faulttolerance.Timeout

/**
 * Registra a chave e executa a ação na mesma transação. Uma repetição concorrente espera o lock da linha;
 * depois do commit o INSERT não insere nada e ela só relê o estado. Qualquer exceção desfaz tudo,
 * inclusive o registro da chave, então uma nova tentativa executa de novo.
 */
@ApplicationScoped
@Timeout(5000)
class JdbcIdempotencyStore(private val ds: DataSource) : IdempotencyStore {

    @Transactional(rollbackOn = [Exception::class])
    override fun <T> once(user: UserId, key: String, action: () -> T, replay: () -> T): T {
        ds.update("DELETE FROM idempotency_keys WHERE created_at < now() - interval '24 hours'")
        val inserted = ds.update(
            "INSERT INTO idempotency_keys (user_id, key) VALUES (?, ?) ON CONFLICT DO NOTHING",
            user.value, key,
        ) > 0
        return if (inserted) action() else replay()
    }
}
