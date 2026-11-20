package app.streaks.adapter.web

import app.streaks.application.user.PasswordHasher
import app.streaks.application.user.UserRepository
import app.streaks.domain.history.stats
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import kotlin.test.Test
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.hasSize

@QuarkusTest
class HabitApiTest {
    @Inject lateinit var users: UserRepository
    @Inject lateinit var hasher: PasswordHasher

    @Test
    fun `criar devolve o habito`() {
        val cookie = loginCookie(newUser(users, hasher))
        asUser(cookie).body(WATER).post("/api/habits").then().statusCode(201)
            .body("name", equalTo("Água"))
            .body("kind", equalTo("QUANTITATIVE"))
            .body("schedule.type", equalTo("DAILY"))
            .body("goal.target", equalTo(2000))
            .body("version", equalTo(0))
            .body("archived", equalTo(false))
    }

    @Test
    fun `todas as agendas e checklist`() {
        val cookie = loginCookie(newUser(users, hasher))
        val body = """{"name":"Treino","icon":"run","color":"#000","category":"","kind":"POSITIVE",
          "schedule":{"type":"EVERY_N","every":2,"unit":"WEEKS","start":"2026-11-02"},
          "goal":{"target":1,"unit":"","increment":1,"mode":"REACH"},
          "checklist":{"steps":[{"title":"Alongar"},{"title":"Correr"}],"required":1}}"""
        val id = createHabit(cookie, body)
        asUser(cookie).get("/api/habits/$id").then().statusCode(200)
            .body("schedule.every", equalTo(2))
            .body("schedule.unit", equalTo("WEEKS"))
            .body("checklist.steps", hasSize<Any>(2))
            .body("checklist.required", equalTo(1))
        asUser(cookie).body("""{"name":"S","icon":"x","color":"#000","category":"","kind":"POSITIVE",
          "schedule":{"type":"WEEKDAYS","weekdays":["MONDAY","FRIDAY"]},
          "goal":{"target":1,"unit":"","increment":1,"mode":"REACH"}}""").post("/api/habits").then().statusCode(201)
            .body("schedule.weekdays", hasSize<Any>(2))
    }

    @Test
    fun `versao velha da 409`() {
        val cookie = loginCookie(newUser(users, hasher))
        val id = createHabit(cookie)
        val patch = WATER.replace("\"name\":\"Água\"", "\"name\":\"Água 2\",\"version\":0")
        asUser(cookie).body(patch).patch("/api/habits/$id").then().statusCode(200).body("version", equalTo(1))
        asUser(cookie).body(patch).patch("/api/habits/$id").then().statusCode(409).body("error", equalTo("conflict")).body("code", equalTo("habit.versionConflict"))
    }

    @Test
    fun `content type errado da 415`() {
        val cookie = loginCookie(newUser(users, hasher))
        asUser(cookie).contentType("text/plain").body(WATER).post("/api/habits").then().statusCode(415)
    }

    @Test
    fun `cria com descricao e allowExtra e devolve no GET`() {
        val cookie = loginCookie(newUser(users, hasher))
        val body = WATER.replace("\"name\":\"Água\"", "\"name\":\"Água\",\"description\":\"Uma garrafa de manhã\",\"allowExtra\":true")
        val id = createHabit(cookie, body)
        asUser(cookie).get("/api/habits/$id").then().statusCode(200)
            .body("description", equalTo("Uma garrafa de manhã"))
            .body("allowExtra", equalTo(true))
    }

    @Test
    fun `nome vazio da 422 com campo`() {
        val cookie = loginCookie(newUser(users, hasher))
        asUser(cookie).body(WATER.replace("\"Água\"", "\"\"")).post("/api/habits")
            .then().statusCode(422).body("error", equalTo("invalid")).body("field", equalTo("name"))
            .body("code", equalTo("habit.name.length"))
    }

    @Test
    fun `json malformado da 422`() {
        val cookie = loginCookie(newUser(users, hasher))
        asUser(cookie).body("""{"name":""").post("/api/habits").then().statusCode(422)
            .body("code", equalTo("request.malformed"))
    }

    @Test
    fun `erro de validacao devolve code e field precisos`() {
        val cookie = loginCookie(newUser(users, hasher))
        asUser(cookie).body(WATER.replace("\"target\":2000", "\"target\":0")).post("/api/habits")
            .then().statusCode(422).body("code", equalTo("goal.target.positive")).body("field", equalTo("goal.target"))
    }

    @Test
    fun `campo obrigatorio ausente da 422`() {
        val cookie = loginCookie(newUser(users, hasher))
        asUser(cookie).body("""{"name":"Sem tipo","schedule":{"type":"DAILY"}}""").post("/api/habits")
            .then().statusCode(422).body("error", equalTo("invalid"))
    }

    @Test
    fun `reordenar e excluir`() {
        val cookie = loginCookie(newUser(users, hasher))
        val a = createHabit(cookie, WATER.replace("Água", "A"))
        val b = createHabit(cookie, WATER.replace("Água", "B"))
        asUser(cookie).body("""{"ids":["$b","$a"]}""").put("/api/habits/order").then().statusCode(204)
        asUser(cookie).get("/api/habits").then().statusCode(200).body("name", equalTo(listOf("B", "A")))
        asUser(cookie).delete("/api/habits/$a").then().statusCode(204)
        asUser(cookie).get("/api/habits").then().body("name", equalTo(listOf("B")))
    }

    @Test
    fun `habito de outro usuario responde 404`() {
        val mine = loginCookie(newUser(users, hasher))
        val theirs = loginCookie(newUser(users, hasher))
        val id = createHabit(mine)
        asUser(theirs).get("/api/habits/$id").then().statusCode(404).body("error", equalTo("not_found")).body("code", equalTo("notFound"))
        asUser(theirs).body(WATER.replace("\"name\":\"Água\"", "\"name\":\"X\",\"version\":0"))
            .patch("/api/habits/$id").then().statusCode(404)
        asUser(theirs).body("""{"value":1,"steps":[]}""").put("/api/habits/$id/entries/${todaySp()}")
            .then().statusCode(404)
        asUser(theirs).delete("/api/habits/$id").then().statusCode(404)
    }

    @Test
    fun `renomear etapa com id devolve o mesmo id`() {
        val cookie = loginCookie(newUser(users, hasher))
        val body = """{"name":"Treino","icon":"run","color":"#000","category":"","kind":"POSITIVE",
          "schedule":{"type":"DAILY"},"checklist":{"steps":[{"title":"Alongar"},{"title":"Correr"}]}}"""
        val id = createHabit(cookie, body)
        val stepId: String = asUser(cookie).get("/api/habits/$id").then().extract().path("checklist.steps[0].id")
        val patch = """{"name":"Treino","icon":"run","color":"#000","category":"","kind":"POSITIVE","version":0,
          "schedule":{"type":"DAILY"},"checklist":{"steps":[{"id":"$stepId","title":"Alongar bem"},{"title":"Força"}]}}"""
        asUser(cookie).body(patch).patch("/api/habits/$id").then().statusCode(200)
            .body("checklist.steps[0].id", equalTo(stepId))
            .body("checklist.steps[0].title", equalTo("Alongar bem"))
    }

    @Test
    fun `today traz a semana e history traz as etapas do dia`() {
        val cookie = loginCookie(newUser(users, hasher))
        val body = """{"name":"Treino","icon":"run","color":"#000","category":"","kind":"POSITIVE",
          "schedule":{"type":"DAILY"},"checklist":{"steps":[{"title":"Alongar"},{"title":"Correr"}]}}"""
        val id = createHabit(cookie, body)
        val stepId: String = asUser(cookie).get("/api/habits/$id").then().extract().path("checklist.steps[0].id")
        val today = todaySp()
        asUser(cookie).body("""{"value":0,"steps":["$stepId"]}""").put("/api/habits/$id/entries/$today").then().statusCode(200)
            .body("cell.checkedSteps[0]", equalTo(stepId))
        asUser(cookie).get("/api/today").then().statusCode(200)
            .body("items[0].week", hasSize<Any>(7))
            .body("items[0].week[6].date", equalTo(today.toString()))
            .body("items[0].week[6].checkedSteps[0]", equalTo(stepId))
        asUser(cookie).queryParam("from", today.toString()).queryParam("to", today.toString())
            .get("/api/habits/$id/history").then().body("[0].checkedSteps[0]", equalTo(stepId))
        asUser(cookie).get("/api/habits/$id/stats").then().body("startedAt", equalTo(today.toString()))
    }
}
