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

    private fun withTimes(times: String, extra: String = "") =
        WATER.replace("\"schedule\"", "\"times\":$times,$extra\"schedule\"")

    @Test
    fun `cria com horarios e devolve ordenado`() {
        val cookie = loginCookie(newUser(users, hasher))
        val id = createHabit(cookie, withTimes("""[{"start":"22:00"},{"start":"10:00","durationMinutes":60}]"""))
        asUser(cookie).get("/api/habits/$id").then().statusCode(200)
            .body("times[0].start", equalTo("10:00"))
            .body("times[0].durationMinutes", equalTo(60))
            .body("times[1].start", equalTo("22:00"))
            .body("times[1].durationMinutes", org.hamcrest.Matchers.nullValue())
            .body("times", hasSize<Any>(2))
    }

    @Test
    fun `horario mal formatado da 422`() {
        val cookie = loginCookie(newUser(users, hasher))
        asUser(cookie).body(withTimes("""[{"start":"9:00"}]""")).post("/api/habits").then().statusCode(422)
            .body("code", equalTo("request.timeFormat")).body("field", equalTo("times[0].start"))
        asUser(cookie).body(withTimes("""[{"start":"24:00"}]""")).post("/api/habits").then().statusCode(422)
            .body("code", equalTo("request.timeFormat"))
    }

    @Test
    fun `checklist com horarios do habito da 422 e etapas aceitam horario`() {
        val cookie = loginCookie(newUser(users, hasher))
        val checklist = """"checklist":{"steps":[{"title":"Alongar","time":{"start":"07:00","durationMinutes":15}},{"title":"Correr"}]},"""
        val base = """{"name":"Treino","icon":"run","color":"#000","category":"","kind":"POSITIVE","schedule":{"type":"DAILY"},"""
        asUser(cookie).body(base + """"times":[{"start":"10:00"}],""" + checklist.dropLast(1) + "}").post("/api/habits").then().statusCode(422)
            .body("code", equalTo("habit.times.checklist"))
        asUser(cookie).body(base + """"checklist":{"steps":[{"title":"Alongar","time":{"start":"7:00"}}]}}""").post("/api/habits").then().statusCode(422)
            .body("code", equalTo("request.timeFormat")).body("field", equalTo("checklist.steps[0].time.start"))
        val id = createHabit(cookie, base + checklist.dropLast(1) + "}")
        asUser(cookie).get("/api/habits/$id").then().statusCode(200)
            .body("checklist.steps[0].time.start", equalTo("07:00"))
            .body("checklist.steps[0].time.durationMinutes", equalTo(15))
            .body("checklist.steps[1].time", org.hamcrest.Matchers.nullValue())
    }

    @Test
    fun `patch sem times limpa os horarios`() {
        val cookie = loginCookie(newUser(users, hasher))
        val id = createHabit(cookie, withTimes("""[{"start":"10:00"}]"""))
        asUser(cookie).body(WATER.replace("\"name\":\"Água\"", "\"name\":\"Água\",\"version\":0")).patch("/api/habits/$id").then().statusCode(200)
            .body("times", hasSize<Any>(0))
    }

    /** O SQL vai como parâmetro `?`: o texto é guardado como veio e o banco não o executa. */
    @Test
    fun `texto com sql ou html e guardado e devolvido literalmente`() {
        val cookie = loginCookie(newUser(users, hasher))
        val sql = "'); DROP TABLE habits;--"
        val html = "<img src=x onerror=alert(1)>"
        val id = createHabit(cookie, WATER.replace("\"name\":\"Água\"", "\"name\":\"$sql\",\"description\":\"$html\"")
            .replace("\"category\":\"saúde\"", "\"category\":\"' OR '1'='1\""))
        asUser(cookie).get("/api/habits/$id").then().statusCode(200)
            .body("name", equalTo(sql)).body("description", equalTo(html)).body("category", equalTo("' OR '1'='1"))
        asUser(cookie).get("/api/habits").then().statusCode(200).body("name", equalTo(listOf(sql)))
    }

    @Test
    fun `cor ou icone fora do formato da 422`() {
        val cookie = loginCookie(newUser(users, hasher))
        asUser(cookie).body(WATER.replace("#3b82f6", "red; background:url(https://x/t)")).post("/api/habits").then().statusCode(422)
            .body("code", equalTo("habit.color.format")).body("field", equalTo("color"))
        asUser(cookie).body(WATER.replace("\"drop\"", "\"<svg onload=alert(1)>\"")).post("/api/habits").then().statusCode(422)
            .body("code", equalTo("habit.icon.format")).body("field", equalTo("icon"))
    }
}
