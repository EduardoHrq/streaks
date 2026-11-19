package app.streaks.adapter.web

import app.streaks.application.habit.GetToday
import io.quarkus.security.Authenticated
import jakarta.ws.rs.GET
import jakarta.ws.rs.Path

@Path("/api/today")
@Authenticated
class TodayResource(private val current: CurrentUser, private val getToday: GetToday) {
    @GET
    fun today(): TodayDto = getToday(current.user).toDto()
}
