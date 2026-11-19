package app.streaks.adapter.web

import app.streaks.application.user.GetMe
import app.streaks.domain.habit.DomainError
import app.streaks.domain.habit.UserId
import app.streaks.domain.user.User
import jakarta.enterprise.context.RequestScoped
import org.eclipse.microprofile.jwt.JsonWebToken
import java.util.UUID

/** O usuário dono do token desta requisição. */
@RequestScoped
class CurrentUser(private val jwt: JsonWebToken, private val getMe: GetMe) {
    val user: User by lazy {
        val subject = jwt.subject ?: throw DomainError.Unauthorized
        getMe(UserId(UUID.fromString(subject)))
    }
}
