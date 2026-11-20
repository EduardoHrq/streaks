package app.streaks.adapter.web.entry

import app.streaks.adapter.web.common.parseDate
import app.streaks.adapter.web.common.parseHabitId
import app.streaks.adapter.web.habit.toDto
import app.streaks.adapter.web.today.toDto
import app.streaks.adapter.web.user.CurrentUser
import app.streaks.adapter.web.user.toDto
import app.streaks.application.entry.DeleteEntry
import app.streaks.application.entry.IncrementEntry
import app.streaks.application.entry.SetEntry
import app.streaks.domain.shared.SubstepId
import io.quarkus.security.Authenticated
import jakarta.ws.rs.Consumes
import jakarta.ws.rs.DELETE
import jakarta.ws.rs.HeaderParam
import jakarta.ws.rs.POST
import jakarta.ws.rs.PUT
import jakarta.ws.rs.Path
import jakarta.ws.rs.PathParam
import jakarta.ws.rs.core.MediaType

@Path("/api/habits/{id}/entries/{date}")
@Authenticated
class EntryResource(
    private val current: CurrentUser,
    private val setEntry: SetEntry,
    private val increment: IncrementEntry,
    private val deleteEntry: DeleteEntry,
) {
    @PUT
    @Consumes(MediaType.APPLICATION_JSON)
    fun put(@PathParam("id") id: String, @PathParam("date") date: String, body: EntryRequest): DayViewDto =
        setEntry(current.user, parseHabitId(id), parseDate("date", date), body.value, body.steps.map(::SubstepId).toSet()).toDto()

    @POST
    @Path("/increment")
    fun increment(
        @PathParam("id") id: String,
        @PathParam("date") date: String,
        @HeaderParam("Idempotency-Key") key: String?,
    ): DayViewDto = increment(current.user, parseHabitId(id), parseDate("date", date), key.orEmpty()).toDto()

    @DELETE
    fun delete(@PathParam("id") id: String, @PathParam("date") date: String): DayViewDto =
        deleteEntry(current.user, parseHabitId(id), parseDate("date", date)).toDto()
}
