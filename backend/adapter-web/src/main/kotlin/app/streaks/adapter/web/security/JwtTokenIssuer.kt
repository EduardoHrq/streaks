package app.streaks.adapter.web.security

import app.streaks.adapter.web.user.AuthResource
import app.streaks.application.user.TokenIssuer
import app.streaks.domain.shared.UserId
import io.smallrye.jwt.build.Jwt
import jakarta.enterprise.context.ApplicationScoped
import java.time.Duration

@ApplicationScoped
class JwtTokenIssuer : TokenIssuer {
    override fun issue(user: UserId): String = Jwt.issuer(ISSUER)
        .subject(user.value.toString())
        .expiresIn(Duration.ofSeconds(AuthResource.MAX_AGE.toLong()))
        .sign()

    companion object {
        const val ISSUER = "streaks"
    }
}
