package app.streaks.adapter.web.user

import app.streaks.adapter.web.security.JwtTokenIssuer
import app.streaks.application.user.RenewSession
import app.streaks.domain.shared.SessionId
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
 * Renovação deslizante: um token autenticado que já passou da metade da vida (6 h) ganha um cookie novo, da mesma
 * sessão, que também tem o prazo estendido. Quem usa o app todo dia não precisa entrar de novo; quem some por mais
 * de 12 h precisa. Sessão encerrada não é renovada.
 */
class TokenRenewal(
    private val jwt: JsonWebToken,
    private val renewSession: RenewSession,
    @param:ConfigProperty(name = "streaks.cookie.secure", defaultValue = "true") private val secure: Boolean,
) {
    @ServerResponseFilter
    fun renew(request: ContainerRequestContext, response: ContainerResponseContext) {
        if (request.uriInfo.path.startsWith("/api/auth")) return
        if (response.status >= 400) return
        val subject = jwt.subject ?: return
        val session = jwt.getClaim<String>(JwtTokenIssuer.SESSION_CLAIM) ?: return
        val issuedAt = jwt.issuedAtTime.takeIf { it > 0 } ?: return
        if (Instant.now().epochSecond - issuedAt < AuthResource.MAX_AGE / 2) return
        val token = renewSession(UserId(UUID.fromString(subject)), SessionId(UUID.fromString(session))) ?: return
        response.headers.add(HttpHeaders.SET_COOKIE, AuthResource.tokenCookie(token, AuthResource.MAX_AGE, secure).toString())
    }
}
