package app.streaks.adapter.web

import app.streaks.application.user.PasswordHasher
import app.streaks.application.user.UserRepository
import com.fasterxml.jackson.databind.ObjectMapper
import io.quarkus.test.junit.QuarkusTest
import io.restassured.response.Response
import jakarta.inject.Inject
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.not
import org.hamcrest.Matchers.hasItem

/**
 * Isolamento entre usuários: com o token de outra pessoa, toda rota que recebe o id de um hábito responde 404
 * e não muda nada. A lista de rotas é conferida contra o contrato OpenAPI: rota nova com `{id}` que não
 * entrar aqui faz o teste falhar.
 */
@QuarkusTest
class OwnershipApiTest {
    @Inject lateinit var users: UserRepository
    @Inject lateinit var hasher: PasswordHasher

    private val day get() = todaySp().toString()

    /** Cada rota com `{id}`, chamada pelo intruso contra o hábito [id] da vítima. */
    private fun attacks(intruder: String, id: String): Map<String, () -> Response> = mapOf(
        "GET /api/habits/{id}" to { asUser(intruder).get("/api/habits/$id") },
        "PATCH /api/habits/{id}" to {
            asUser(intruder).body(WATER.replace("\"name\":\"Água\"", "\"name\":\"Invadido\",\"version\":0")).patch("/api/habits/$id")
        },
        "DELETE /api/habits/{id}" to { asUser(intruder).delete("/api/habits/$id") },
        "GET /api/habits/{id}/history" to { asUser(intruder).get("/api/habits/$id/history?from=$day&to=$day") },
        "GET /api/habits/{id}/stats" to { asUser(intruder).get("/api/habits/$id/stats") },
        "PUT /api/habits/{id}/entries/{date}" to {
            asUser(intruder).body("""{"value":250,"steps":[]}""").put("/api/habits/$id/entries/$day")
        },
        "POST /api/habits/{id}/entries/{date}/increment" to {
            asUser(intruder).header("Idempotency-Key", "intruso-${System.nanoTime()}").post("/api/habits/$id/entries/$day/increment")
        },
        "DELETE /api/habits/{id}/entries/{date}" to { asUser(intruder).delete("/api/habits/$id/entries/$day") },
    )

    @Test
    fun `toda rota com id de habito de outro usuario responde 404 e nao muda nada`() {
        val victim = loginCookie(newUser(users, hasher))
        val intruder = loginCookie(newUser(users, hasher))
        val id = createHabit(victim)
        asUser(victim).body("""{"value":500,"steps":[]}""").put("/api/habits/$id/entries/$day").then().statusCode(200)

        attacks(intruder, id).forEach { (route, call) ->
            val response = call()
            assertEquals(404, response.statusCode, "$route respondeu ${response.statusCode}: ${response.body.asString()}")
            response.then().body("code", equalTo("notFound"))
        }

        asUser(victim).get("/api/habits/$id").then().statusCode(200).body("name", equalTo("Água")).body("version", equalTo(0))
        asUser(victim).get("/api/habits/$id/history?from=$day&to=$day").then().statusCode(200).body("[0].value", equalTo(500))
    }

    @Test
    fun `listas e reordenacao nao enxergam nem mexem no habito de outro usuario`() {
        val victim = loginCookie(newUser(users, hasher))
        val intruder = loginCookie(newUser(users, hasher))
        val first = createHabit(victim, WATER.replace("\"name\":\"Água\"", "\"name\":\"A\""))
        val second = createHabit(victim, WATER.replace("\"name\":\"Água\"", "\"name\":\"B\""))

        asUser(intruder).get("/api/habits").then().statusCode(200).body("id", not(hasItem(first)))
        asUser(intruder).get("/api/today").then().statusCode(200).body("items.habit.id", not(hasItem(first)))
        asUser(intruder).body("""{"ids":["$second","$first"]}""").put("/api/habits/order").then().statusCode(204)

        asUser(victim).get("/api/habits").then().body("name", equalTo(listOf("A", "B")))
    }

    @Test
    fun `toda rota com id de habito no contrato esta coberta pelo teste de isolamento`() {
        val paths = ObjectMapper().readTree(Path.of("target/openapi/openapi.json").toFile())["paths"]
        val inContract = paths.properties().filter { "{id}" in it.key }.flatMap { (path, ops) ->
            ops.properties().map { "${it.key.uppercase()} $path" }
        }.toSet()
        assertEquals(inContract, attacks("", "x").keys)
    }
}
