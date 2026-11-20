package app.streaks.adapter.web.habit

import app.streaks.adapter.web.common.parseDate
import app.streaks.adapter.web.common.parseHabitId
import app.streaks.adapter.web.entry.toDto
import app.streaks.adapter.web.today.DayCellDto
import app.streaks.adapter.web.today.StatsDto
import app.streaks.adapter.web.today.toDto
import app.streaks.adapter.web.user.CurrentUser
import app.streaks.adapter.web.user.toDto
import app.streaks.application.habit.CreateHabit
import app.streaks.application.habit.DeleteHabit
import app.streaks.application.habit.HabitRepository
import app.streaks.application.habit.ListHabits
import app.streaks.application.habit.ReorderHabits
import app.streaks.application.habit.UpdateHabit
import app.streaks.application.today.GetHabitHistory
import app.streaks.application.today.GetHabitStats
import app.streaks.domain.history.stats
import app.streaks.domain.shared.DomainError
import app.streaks.domain.shared.ErrorCode
import io.quarkus.security.Authenticated
import jakarta.ws.rs.Consumes
import jakarta.ws.rs.DELETE
import jakarta.ws.rs.GET
import jakarta.ws.rs.PATCH
import jakarta.ws.rs.POST
import jakarta.ws.rs.PUT
import jakarta.ws.rs.Path
import jakarta.ws.rs.PathParam
import jakarta.ws.rs.QueryParam
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response

@Path("/api/habits")
@Authenticated
class HabitResource(
    private val current: CurrentUser,
    private val habits: HabitRepository,
    private val create: CreateHabit,
    private val update: UpdateHabit,
    private val delete: DeleteHabit,
    private val reorder: ReorderHabits,
    private val list: ListHabits,
    private val history: GetHabitHistory,
    private val stats: GetHabitStats,
) {
    @GET
    fun list(): List<HabitDto> = list(current.user).map { it.toDto() }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    fun create(body: HabitRequest): Response =
        Response.status(201).entity(create(current.user, body.toCommand()).toDto()).build()

    @PUT
    @Path("/order")
    @Consumes(MediaType.APPLICATION_JSON)
    fun reorder(body: ReorderRequest): Response {
        reorder(current.user, body.ids.map(::parseHabitId))
        return Response.noContent().build()
    }

    @GET
    @Path("/{id}")
    fun get(@PathParam("id") id: String): HabitDto =
        (habits.find(current.user.id, parseHabitId(id)) ?: throw DomainError.NotFound("habit")).toDto()

    @PATCH
    @Path("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    fun update(@PathParam("id") id: String, body: HabitRequest): HabitDto {
        val version = body.version ?: throw DomainError.Invalid("version", ErrorCode.REQUEST_REQUIRED, "required")
        return update(current.user, parseHabitId(id), version, body.toCommand()).toDto()
    }

    @DELETE
    @Path("/{id}")
    fun delete(@PathParam("id") id: String): Response {
        delete(current.user, parseHabitId(id))
        return Response.noContent().build()
    }

    @GET
    @Path("/{id}/history")
    fun history(@PathParam("id") id: String, @QueryParam("from") from: String?, @QueryParam("to") to: String?): List<DayCellDto> =
        history(current.user, parseHabitId(id), parseDate("from", from), parseDate("to", to)).map { it.toDto() }

    @GET
    @Path("/{id}/stats")
    fun stats(@PathParam("id") id: String): StatsDto = stats(current.user, parseHabitId(id)).toDto()
}
