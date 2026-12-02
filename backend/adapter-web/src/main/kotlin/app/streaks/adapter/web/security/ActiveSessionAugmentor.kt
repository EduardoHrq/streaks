package app.streaks.adapter.web.security

import app.streaks.application.user.CheckSession
import app.streaks.domain.shared.SessionId
import app.streaks.domain.shared.UserId
import io.quarkus.security.identity.AuthenticationRequestContext
import io.quarkus.security.identity.SecurityIdentity
import io.quarkus.security.identity.SecurityIdentityAugmentor
import io.quarkus.security.runtime.QuarkusSecurityIdentity
import io.smallrye.mutiny.Uni
import jakarta.enterprise.context.ApplicationScoped
import java.util.UUID
import org.eclipse.microprofile.jwt.JsonWebToken

/**
 * Assinatura válida não basta: o token só autentica se a sessão dele ainda estiver aberta. Feito aqui, uma vez,
 * vale para toda rota `@Authenticated`, inclusive as que ainda não existem.
 *
 * Sessão encerrada vira ANÔNIMO, não erro: as rotas autenticadas respondem 401, e as públicas (entrar, sair)
 * continuam funcionando com o cookie velho que o navegador ainda manda.
 */
@ApplicationScoped
class ActiveSessionAugmentor(private val check: CheckSession) : SecurityIdentityAugmentor {
    override fun augment(identity: SecurityIdentity, context: AuthenticationRequestContext): Uni<SecurityIdentity> {
        val jwt = identity.principal as? JsonWebToken
        if (identity.isAnonymous || jwt == null) return Uni.createFrom().item(identity)
        return context.runBlocking { if (isActive(jwt)) identity else ANONYMOUS }
    }

    private fun isActive(jwt: JsonWebToken): Boolean = runCatching {
        val session = jwt.getClaim<String>(JwtTokenIssuer.SESSION_CLAIM) ?: return false
        check(UserId(UUID.fromString(jwt.subject)), SessionId(UUID.fromString(session)))
    }.getOrDefault(false)

    private companion object {
        val ANONYMOUS: SecurityIdentity = QuarkusSecurityIdentity.builder().setAnonymous(true).build()
    }
}
