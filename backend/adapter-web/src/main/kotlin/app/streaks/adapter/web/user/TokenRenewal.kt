package app.streaks.adapter.web.user

import app.streaks.application.user.TokenIssuer
import app.streaks.domain.shared.UserId
import jakarta.ws.rs.container.ContainerRequestContext
import jakarta.ws.rs.container.ContainerResponseContext
import jakarta.ws.rs.core.HttpHeaders
import java.time.Instant
import java.util.UUID
import org.eclipse.microprofile.config.inject.ConfigProperty
import org.eclipse.microprofile.jwt.JsonWebToken
import org.jboss.resteasy.reactive.server.ServerResponseFilter

/**
 * Renovação deslizante: um token autenticado que já passou da metade da vida (6 h) ganha um cookie novo.
 * Quem usa o app todo dia não precisa entrar de novo; quem some por mais de 12 h precisa.
 */
class TokenRenewal(
    private val jwt: JsonWebToken,
    private val tokens: TokenIssuer,
    @param:ConfigProperty(name = "streaks.cookie.secure", defaultValue = "true") private val secure: Boolean,
) {
    @ServerResponseFilter
    fun renew(request: ContainerRequestContext, response: ContainerResponseContext) {
        if (request.uriInfo.path.startsWith("/api/auth")) return
        if (response.status >= 400) return
        val subject = jwt.subject ?: return
        val issuedAt = jwt.issuedAtTime.takeIf { it > 0 } ?: return
        if (Instant.now().epochSecond - issuedAt < AuthResource.MAX_AGE / 2) return
        val token = tokens.issue(UserId(UUID.fromString(subject)))
        response.headers.add(HttpHeaders.SET_COOKIE, AuthResource.tokenCookie(token, AuthResource.MAX_AGE, secure).toString())
    }
}
