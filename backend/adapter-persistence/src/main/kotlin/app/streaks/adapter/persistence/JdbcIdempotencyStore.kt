package app.streaks.adapter.persistence

import app.streaks.application.port.IdempotencyStore
import app.streaks.domain.habit.UserId
import com.fasterxml.jackson.databind.ObjectMapper
import jakarta.enterprise.context.ApplicationScoped
import jakarta.transaction.Transactional
import org.eclipse.microprofile.faulttolerance.Timeout
import javax.sql.DataSource

/**
 * Grava a chave antes de executar a ação, na mesma transação. Uma repetição concorrente espera o lock
 * da linha e, depois do commit, encontra a resposta salva em vez de executar de novo.
 */
@ApplicationScoped
@Transactional
@Timeout(5000)
class JdbcIdempotencyStore(private val ds: DataSource, private val mapper: ObjectMapper) : IdempotencyStore {

    override fun <T : Any> once(user: UserId, key: String, type: Class<T>, action: () -> T): T {
        ds.update("DELETE FROM idempotency_keys WHERE created_at < now() - interval '24 hours'")
        val inserted = ds.update(
            "INSERT INTO idempotency_keys (user_id, key) VALUES (?, ?) ON CONFLICT DO NOTHING",
            user.value, key,
        ) > 0
        if (!inserted) {
            val saved = ds.query(
                "SELECT response::text FROM idempotency_keys WHERE user_id = ? AND key = ?", user.value, key,
            ) { it.getString(1) }.firstOrNull()
            if (saved != null) return mapper.readValue(saved, type)
        }
        val result = action()
        ds.update(
            "UPDATE idempotency_keys SET response = ?::jsonb WHERE user_id = ? AND key = ?",
            mapper.writeValueAsString(result), user.value, key,
        )
        return result
    }
}
