package app.streaks.adapter.web.security

import app.streaks.application.user.PasswordHasher
import io.quarkus.elytron.security.common.BcryptUtil
import jakarta.enterprise.context.ApplicationScoped

@ApplicationScoped
class BcryptPasswordHasher : PasswordHasher {
    override fun hash(raw: String): String = BcryptUtil.bcryptHash(raw)
    override fun matches(raw: String, hash: String): Boolean = runCatching { BcryptUtil.matches(raw, hash) }.getOrDefault(false)
}
