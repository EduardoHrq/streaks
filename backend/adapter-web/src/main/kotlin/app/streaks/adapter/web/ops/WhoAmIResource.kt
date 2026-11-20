package app.streaks.adapter.web.ops

import io.quarkus.security.Authenticated
import jakarta.ws.rs.GET
import jakarta.ws.rs.Path
import org.eclipse.microprofile.config.inject.ConfigProperty

/** Mostra qual réplica respondeu: serve para ver o balanceamento entre pods. */
@Path("/api/whoami")
@Authenticated
class WhoAmIResource(
    @param:ConfigProperty(name = "streaks.pod-name") private val pod: String,
    @param:ConfigProperty(name = "quarkus.application.version") private val version: String,
) {
    @GET
    fun whoami() = WhoAmIDto(pod, version)
}
