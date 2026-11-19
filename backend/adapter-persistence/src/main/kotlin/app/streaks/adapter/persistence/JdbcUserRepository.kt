package app.streaks.adapter.persistence

import app.streaks.application.port.UserRepository
import app.streaks.domain.habit.UserId
import app.streaks.domain.user.User
import jakarta.enterprise.context.ApplicationScoped
import jakarta.transaction.Transactional
import org.eclipse.microprofile.faulttolerance.Retry
import org.eclipse.microprofile.faulttolerance.Timeout
import java.sql.SQLTransientException
import java.sql.ResultSet
import java.time.DayOfWeek
import java.time.ZoneId
import javax.sql.DataSource

@ApplicationScoped
@Transactional
@Timeout(2000)
class JdbcUserRepository(private val ds: DataSource) : UserRepository {

    @Retry(maxRetries = 2, delay = 100, retryOn = [SQLTransientException::class])
    override fun findByEmail(email: String): User? =
        ds.query("SELECT * FROM users WHERE email = ?", email.lowercase(), map = ::map).firstOrNull()

    @Retry(maxRetries = 2, delay = 100, retryOn = [SQLTransientException::class])
    override fun find(id: UserId): User? =
        ds.query("SELECT * FROM users WHERE id = ?", id.value, map = ::map).firstOrNull()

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
}
