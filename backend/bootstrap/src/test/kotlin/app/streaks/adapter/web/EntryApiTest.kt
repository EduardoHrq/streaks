package app.streaks.adapter.web

import app.streaks.application.user.PasswordHasher
import app.streaks.application.user.UserRepository
import app.streaks.domain.habit.canIncrement
import app.streaks.domain.history.currentStreak
import app.streaks.domain.history.stats
import app.streaks.domain.history.strength
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import kotlin.test.Test
import kotlin.test.assertEquals
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.hasSize

@QuarkusTest
class EntryApiTest {
    @Inject lateinit var users: UserRepository
    @Inject lateinit var hasher: PasswordHasher

    @Test
    fun `data futura da 422`() {
        val cookie = loginCookie(newUser(users, hasher))
        val id = createHabit(cookie)
        asUser(cookie).body("""{"value":1,"steps":[]}""").put("/api/habits/$id/entries/${todaySp().plusDays(2)}")
            .then().statusCode(422).body("error", equalTo("future_date")).body("code", equalTo("entry.futureDate"))
    }

    @Test
    fun `definir valor devolve o dia pronto`() {
        val cookie = loginCookie(newUser(users, hasher))
        val id = createHabit(cookie)
        asUser(cookie).body("""{"value":1000,"steps":[]}""").put("/api/habits/$id/entries/${todaySp()}")
            .then().statusCode(200)
            .body("habitId", equalTo(id))
            .body("cell.state", equalTo("PARTIAL"))
            .body("cell.fraction", equalTo(0.5f))
    }

    @Test
    fun `incremento idempotente`() {
        val cookie = loginCookie(newUser(users, hasher))
        val id = createHabit(cookie)
        val url = "/api/habits/$id/entries/${todaySp()}/increment"
        val first = asUser(cookie).header("Idempotency-Key", "abc").post(url).then().statusCode(200).extract().asString()
        val second = asUser(cookie).header("Idempotency-Key", "abc").post(url).then().statusCode(200).extract().asString()
        assertEquals(first, second)
        asUser(cookie).get("/api/today").then().body("items[0].cell.value", equalTo(250))
        asUser(cookie).header("Idempotency-Key", "def").post(url).then().statusCode(200).body("cell.value", equalTo(500))
    }

    @Test
    fun `incremento sem chave da 422`() {
        val cookie = loginCookie(newUser(users, hasher))
        val id = createHabit(cookie)
        asUser(cookie).post("/api/habits/$id/entries/${todaySp()}/increment").then().statusCode(422)
    }

    @Test
    fun `historico e estatisticas`() {
        val cookie = loginCookie(newUser(users, hasher))
        val id = createHabit(cookie)
        val today = todaySp()
        asUser(cookie).body("""{"value":2000,"steps":[]}""").put("/api/habits/$id/entries/$today").then().statusCode(200)
        asUser(cookie).queryParam("from", today.minusDays(6).toString()).queryParam("to", today.toString())
            .get("/api/habits/$id/history").then().statusCode(200)
            .body("$", hasSize<Any>(7))
            .body("[6].state", equalTo("DONE"))
            .body("[0].state", equalTo("BEFORE_START"))
        asUser(cookie).get("/api/habits/$id/stats").then().statusCode(200)
            .body("currentStreak", equalTo(1)).body("strength", equalTo(100))
        asUser(cookie).delete("/api/habits/$id/entries/$today").then().statusCode(200)
            .body("cell.state", equalTo("TODAY_PENDING"))
    }

    @Test
    fun `data invalida na url da 422`() {
        val cookie = loginCookie(newUser(users, hasher))
        val id = createHabit(cookie)
        asUser(cookie).body("""{"value":1,"steps":[]}""").put("/api/habits/$id/entries/ontem").then().statusCode(422)
    }

    @Test
    fun `today traz canIncrement e incremento na meta da 422`() {
        val cookie = loginCookie(newUser(users, hasher))
        val id = createHabit(cookie)
        asUser(cookie).get("/api/today").then().body("items[0].canIncrement", equalTo(true))
        asUser(cookie).body("""{"value":2000,"steps":[]}""").put("/api/habits/$id/entries/${todaySp()}")
            .then().statusCode(200).body("canIncrement", equalTo(false))
        asUser(cookie).header("Idempotency-Key", "cap").post("/api/habits/$id/entries/${todaySp()}/increment")
            .then().statusCode(422).body("code", equalTo("entry.limitReached"))
        asUser(cookie).get("/api/today").then().body("items[0].canIncrement", equalTo(false))
    }
}
