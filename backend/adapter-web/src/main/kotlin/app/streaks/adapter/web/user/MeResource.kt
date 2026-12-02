package app.streaks.adapter.web.user

import app.streaks.adapter.web.entry.toDto
import app.streaks.adapter.web.habit.toDto
import app.streaks.adapter.web.today.toDto
import app.streaks.application.user.LogoutEverywhere
import app.streaks.application.user.UpdateSettings
import io.quarkus.security.Authenticated
import jakarta.ws.rs.Consumes
import jakarta.ws.rs.DELETE
import jakarta.ws.rs.GET
import jakarta.ws.rs.PATCH
import jakarta.ws.rs.Path
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response
import org.eclipse.microprofile.config.inject.ConfigProperty

@Path("/api/me")
@Authenticated
class MeResource(
    private val current: CurrentUser,
    private val updateSettings: UpdateSettings,
    private val logoutEverywhere: LogoutEverywhere,
    @param:ConfigProperty(name = "streaks.cookie.secure", defaultValue = "true") private val secure: Boolean,
) {
    @GET
    fun me(): MeDto = current.user.toDto()

    @PATCH
    @Path("/settings")
    @Consumes(MediaType.APPLICATION_JSON)
    fun settings(body: SettingsRequest): MeDto = updateSettings(current.user.id, body.timezone, body.weekStart).toDto()

    /** Sair de todos os aparelhos: encerra todas as sessões do usuário, inclusive esta. */
    @DELETE
    @Path("/sessions")
    fun sessions(): Response {
        logoutEverywhere(current.user.id)
        return Response.noContent().cookie(AuthResource.tokenCookie("", 0, secure)).build()
    }
}
