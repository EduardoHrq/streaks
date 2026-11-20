package app.streaks.adapter.web.today

import app.streaks.adapter.web.entry.toDto
import app.streaks.adapter.web.habit.toDto
import app.streaks.adapter.web.user.CurrentUser
import app.streaks.adapter.web.user.toDto
import app.streaks.application.today.GetToday
import io.quarkus.security.Authenticated
import jakarta.ws.rs.GET
import jakarta.ws.rs.Path

@Path("/api/today")
@Authenticated
class TodayResource(private val current: CurrentUser, private val getToday: GetToday) {
    @GET
    fun today(): TodayDto = getToday(current.user).toDto()
}
