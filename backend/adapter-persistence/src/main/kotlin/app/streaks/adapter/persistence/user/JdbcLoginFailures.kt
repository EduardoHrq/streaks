package app.streaks.adapter.persistence.user

import app.streaks.adapter.persistence.jdbc.query
import app.streaks.adapter.persistence.jdbc.update
import app.streaks.application.user.LoginFailures
import jakarta.enterprise.context.ApplicationScoped
import jakarta.transaction.Transactional
import java.time.Instant
import javax.sql.DataSource
import org.eclipse.microprofile.faulttolerance.Timeout

/** No banco, e não na memória do pod: as réplicas do backend somam as mesmas tentativas. */
@ApplicationScoped
@Transactional
@Timeout(2000)
class JdbcLoginFailures(private val ds: DataSource) : LoginFailures {

    override fun countSince(email: String, since: Instant): Int =
        ds.query("SELECT count(*) FROM login_failures WHERE email = ? AND failed_at > ?", email, since.utc()) { it.getInt(1) }.single()

    override fun record(email: String, at: Instant) {
        ds.update("DELETE FROM login_failures WHERE failed_at < now() - interval '1 day'")
        ds.update("INSERT INTO login_failures (email, failed_at) VALUES (?, ?)", email, at.utc())
    }

    override fun clear(email: String) {
        ds.update("DELETE FROM login_failures WHERE email = ?", email)
    }
}
