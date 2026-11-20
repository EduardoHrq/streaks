package app.streaks.adapter.persistence.user

import app.streaks.adapter.persistence.jdbc.query
import app.streaks.adapter.persistence.jdbc.update
import app.streaks.adapter.persistence.jdbc.uuid
import app.streaks.application.user.UserRepository
import app.streaks.domain.shared.UserId
import app.streaks.domain.user.User
import jakarta.enterprise.context.ApplicationScoped
import jakarta.transaction.Transactional
import java.sql.ResultSet
import java.sql.SQLTransientException
import java.time.DayOfWeek
import java.time.ZoneId
import javax.sql.DataSource
import org.eclipse.microprofile.faulttolerance.Retry
import org.eclipse.microprofile.faulttolerance.Timeout

@ApplicationScoped
@Transactional
@Timeout(2000)
class JdbcUserRepository(private val ds: DataSource) : UserRepository {

    // Leitura sem transação própria (junta-se a uma que já exista): assim a nova tentativa não cai
    // numa transação que o Postgres já abortou depois do primeiro erro.
    @Transactional(Transactional.TxType.SUPPORTS)
    @Retry(maxRetries = 2, delay = 100, retryOn = [SQLTransientException::class])
    override fun findByEmail(email: String): User? =
        ds.query("SELECT $COLUMNS FROM users WHERE email = ?", email.lowercase(), map = ::map).firstOrNull()

    // Leitura sem transação própria (junta-se a uma que já exista): assim a nova tentativa não cai
    // numa transação que o Postgres já abortou depois do primeiro erro.
    @Transactional(Transactional.TxType.SUPPORTS)
    @Retry(maxRetries = 2, delay = 100, retryOn = [SQLTransientException::class])
    override fun find(id: UserId): User? =
        ds.query("SELECT $COLUMNS FROM users WHERE id = ?", id.value, map = ::map).firstOrNull()

    override fun insert(user: User) {
        ds.update(
            "INSERT INTO users (id, email, password_hash, timezone, week_start) VALUES (?, ?, ?, ?, ?)",
            user.id.value, user.email.lowercase(), user.passwordHash, user.timezone.id, user.weekStart.name,
        )
    }

    override fun update(user: User) {
        ds.update(
            "UPDATE users SET email = ?, password_hash = ?, timezone = ?, week_start = ? WHERE id = ?",
            user.email.lowercase(), user.passwordHash, user.timezone.id, user.weekStart.name, user.id.value,
        )
    }

    override fun count(): Long = ds.query("SELECT count(*) FROM users") { it.getLong(1) }.single()

    private fun map(rs: ResultSet) = User(
        id = UserId(rs.uuid("id")),
        email = rs.getString("email"),
        passwordHash = rs.getString("password_hash"),
        timezone = ZoneId.of(rs.getString("timezone")),
        weekStart = DayOfWeek.valueOf(rs.getString("week_start")),
    )

    private companion object {
        const val COLUMNS = "id, email, password_hash, timezone, week_start"
    }
}
