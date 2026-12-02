package app.streaks.adapter.web.security

import app.streaks.application.user.SessionPolicy
import app.streaks.application.user.TokenIssuer
import app.streaks.domain.shared.SessionId
import app.streaks.domain.shared.UserId
import io.smallrye.jwt.build.Jwt
import jakarta.enterprise.context.ApplicationScoped

@ApplicationScoped
class JwtTokenIssuer : TokenIssuer {
    override fun issue(user: UserId, session: SessionId): String = Jwt.issuer(ISSUER)
        .subject(user.value.toString())
        .claim(SESSION_CLAIM, session.value.toString())
        .expiresIn(SessionPolicy.TTL)
        .sign()

    companion object {
        const val ISSUER = "streaks"

        /** O id da sessão (linha em `sessions`) a que o token pertence. */
        const val SESSION_CLAIM = "sid"
    }
}
