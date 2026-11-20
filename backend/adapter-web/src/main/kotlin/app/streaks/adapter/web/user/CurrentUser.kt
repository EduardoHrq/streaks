package app.streaks.adapter.web.user

import app.streaks.application.user.GetMe
import app.streaks.domain.shared.DomainError
import app.streaks.domain.shared.UserId
import app.streaks.domain.user.User
import jakarta.enterprise.context.RequestScoped
import java.util.UUID
import org.eclipse.microprofile.jwt.JsonWebToken

/** O usuário dono do token desta requisição. */
@RequestScoped
class CurrentUser(private val jwt: JsonWebToken, private val getMe: GetMe) {
    val user: User by lazy {
        val subject = jwt.subject ?: throw DomainError.Unauthorized
        getMe(UserId(UUID.fromString(subject)))
    }
}
