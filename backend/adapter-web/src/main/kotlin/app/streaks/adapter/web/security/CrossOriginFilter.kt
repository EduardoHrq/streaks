package app.streaks.adapter.web.security

import app.streaks.adapter.web.error.errorResponse
import app.streaks.domain.shared.ErrorCode
import jakarta.ws.rs.container.ContainerRequestContext
import jakarta.ws.rs.core.Response
import org.eclipse.microprofile.config.inject.ConfigProperty
import org.jboss.resteasy.reactive.server.ServerRequestFilter

/**
 * Contra CSRF: o navegador manda o cookie de login até em pedidos que OUTRO site dispara, mas também manda
 * de onde o pedido veio, e a página não consegue falsificar isso.
 *
 * - Leitura (GET, HEAD, OPTIONS) passa: não muda nada, e sem CORS liberado o outro site não lê a resposta.
 * - Com `Origin`, só passa se for exatamente um endereço do app (esquema, host e porta). `null` não passa.
 * - Sem `Origin`, o `Sec-Fetch-Site` do navegador decide: pedido de outro site não passa.
 * - Sem nenhum dos dois não é navegador (curl, script): não há cookie alheio sendo abusado, então passa.
 */
object OriginPolicy {
    private val SAFE_METHODS = setOf("GET", "HEAD", "OPTIONS")
    private val SAME_ORIGIN_FETCH = setOf("same-origin", "none")

    fun allows(method: String, origin: String?, fetchSite: String?, allowedOrigins: Set<String>): Boolean = when {
        method.uppercase() in SAFE_METHODS -> true
        origin != null -> origin in allowedOrigins
        fetchSite != null -> fetchSite.lowercase() in SAME_ORIGIN_FETCH
        else -> true
    }
}

class CrossOriginFilter(
    /** Os endereços do próprio app (`STREAKS_ALLOWED_ORIGINS`). Sem valor, o app não sobe. */
    @param:ConfigProperty(name = "streaks.allowed-origins") allowedOrigins: List<String>,
) {
    private val allowed = allowedOrigins.map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    @ServerRequestFilter(preMatching = true)
    fun check(request: ContainerRequestContext): Response? {
        if (!request.uriInfo.path.startsWith("/api")) return null
        val ok = OriginPolicy.allows(
            request.method, request.getHeaderString("Origin"), request.getHeaderString("Sec-Fetch-Site"), allowed,
        )
        return if (ok) null else errorResponse(403, "forbidden", ErrorCode.REQUEST_CROSS_ORIGIN, "cross-origin request refused")
    }
}
