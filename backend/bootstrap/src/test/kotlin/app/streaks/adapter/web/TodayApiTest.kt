package app.streaks.adapter.web

import app.streaks.application.user.PasswordHasher
import app.streaks.application.user.UserRepository
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import kotlin.test.Test
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.hasSize
import org.hamcrest.Matchers.nullValue

@QuarkusTest
class TodayApiTest {
    @Inject lateinit var users: UserRepository
    @Inject lateinit var hasher: PasswordHasher

    @Test
    fun `sem date devolve hoje com secoes e semana de 7 dias`() {
        val cookie = loginCookie(newUser(users, hasher))
        createHabit(cookie)
        asUser(cookie).get("/api/today").then().statusCode(200)
            .body("date", equalTo(todaySp().toString()))
            .body("sections", hasSize<Any>(1))
            .body("sections[0].kind", equalTo("ANYTIME"))
            .body("sections[0].start", nullValue())
            .body("weekSummary.days", hasSize<Any>(7))
    }

    @Test
    fun `date pedida vira o dia e a semana termina nele`() {
        val cookie = loginCookie(newUser(users, hasher))
        createHabit(cookie)
        asUser(cookie).queryParam("date", "2026-11-17").get("/api/today").then().statusCode(200)
            .body("date", equalTo("2026-11-17"))
            .body("items[0].week[6].date", equalTo("2026-11-17"))
    }

    @Test
    fun `date mal formada da 422`() {
        val cookie = loginCookie(newUser(users, hasher))
        asUser(cookie).queryParam("date", "17-11-2026").get("/api/today").then().statusCode(422)
            .body("code", equalTo("request.dateFormat")).body("field", equalTo("date"))
    }

    @Test
    fun `date extrema da 422 e nao 500`() {
        val cookie = loginCookie(newUser(users, hasher))
        for (raw in listOf("-999999999-01-01", "+999999999-12-31", "0000-12-31", "+10000-01-01")) {
            asUser(cookie).queryParam("date", raw).get("/api/today").then().statusCode(422)
                .body("code", equalTo("request.dateFormat")).body("field", equalTo("date"))
        }
    }

    @Test
    fun `etapa com horario marcada vira linha com stepId`() {
        val cookie = loginCookie(newUser(users, hasher))
        val body = """{"name":"Manhã","icon":"sun","color":"#000","category":"","kind":"POSITIVE",
          "schedule":{"type":"DAILY"},"goal":{"target":1,"unit":"","increment":1,"mode":"REACH"},
          "checklist":{"steps":[{"title":"Alongar","time":{"start":"10:00","durationMinutes":30}},{"title":"Correr"}]}}"""
        val id = createHabit(cookie, body)
        val stepId: String = asUser(cookie).get("/api/habits/$id").then().extract().path("checklist.steps[0].id")
        asUser(cookie).body("""{"value":0,"steps":["$stepId"]}""").put("/api/habits/$id/entries/${todaySp()}").then().statusCode(200)
        asUser(cookie).get("/api/today").then().statusCode(200)
            .body("sections.find { it.kind == 'TIMED' }.start", equalTo("10:00"))
            .body("sections.find { it.kind == 'TIMED' }.rows[0].habitId", equalTo(id))
            .body("sections.find { it.kind == 'TIMED' }.rows[0].stepId", equalTo(stepId))
            .body("sections.find { it.kind == 'TIMED' }.rows[0].start", equalTo("10:00"))
            .body("sections.find { it.kind == 'TIMED' }.rows[0].durationMinutes", equalTo(30))
            .body("sections.find { it.kind == 'TIMED' }.rows[0].end", equalTo("10:30"))
            .body("sections.find { it.kind == 'TIMED' }.rows[0].stepDone", equalTo(true))
    }
}
