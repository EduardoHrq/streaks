package app.streaks.adapter.web.user

import app.streaks.adapter.web.entry.toDto
import app.streaks.adapter.web.habit.toDto
import app.streaks.adapter.web.today.toDto
import app.streaks.application.user.UpdateSettings
import io.quarkus.security.Authenticated
import jakarta.ws.rs.Consumes
import jakarta.ws.rs.GET
import jakarta.ws.rs.PATCH
import jakarta.ws.rs.Path
import jakarta.ws.rs.core.MediaType

@Path("/api/me")
@Authenticated
class MeResource(private val current: CurrentUser, private val updateSettings: UpdateSettings) {
    @GET
    fun me(): MeDto = current.user.toDto()

    @PATCH
    @Path("/settings")
    @Consumes(MediaType.APPLICATION_JSON)
    fun settings(body: SettingsRequest): MeDto = updateSettings(current.user.id, body.timezone, body.weekStart).toDto()
}
