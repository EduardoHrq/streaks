package app.streaks.adapter.web.today

import app.streaks.adapter.web.common.parseDate
import app.streaks.adapter.web.entry.toDto
import app.streaks.adapter.web.habit.toDto
import app.streaks.adapter.web.user.CurrentUser
import app.streaks.adapter.web.user.toDto
import app.streaks.application.today.GetToday
import io.quarkus.security.Authenticated
import jakarta.ws.rs.GET
import jakarta.ws.rs.Path
import jakarta.ws.rs.QueryParam
import org.eclipse.microprofile.openapi.annotations.parameters.Parameter

@Path("/api/today")
@Authenticated
class TodayResource(private val current: CurrentUser, private val getToday: GetToday) {
    @GET
    fun today(
        @Parameter(required = false, description = "O dia (yyyy-mm-dd); sem ele, hoje no fuso do usuário.") @QueryParam("date") date: String?,
    ): TodayDto = getToday(current.user, date?.let { parseDate("date", it) }).toDto()
}
