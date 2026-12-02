package app.streaks.adapter.web

import app.streaks.application.user.PasswordHasher
import app.streaks.application.user.UserRepository
import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import io.restassured.response.Response
import io.restassured.specification.RequestSpecification
import jakarta.inject.Inject
import kotlin.test.Test
import kotlin.test.assertEquals
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.hasSize

/**
 * CSRF: o navegador manda o cookie de login junto com pedidos que OUTRO site dispara (form, fetch). O que
 * denuncia esses pedidos é o cabeçalho Origin, que a página não consegue falsificar. Pedido que muda algo
 * (POST, PUT, PATCH, DELETE) só passa vindo do próprio app (`streaks.allowed-origins`; no teste,
 * http://localhost:8081).
 */
@QuarkusTest
class CrossOriginApiTest {
    @Inject lateinit var users: UserRepository
    @Inject lateinit var hasher: PasswordHasher

    private val app = "http://localhost:8081"
    private val evil = "https://site-malicioso.example"
    private val day get() = todaySp().toString()

    private fun RequestSpecification.from(origin: String) = header("Origin", origin)

    private fun Response.rejected() {
        assertEquals(403, statusCode, body.asString())
        then().body("error", equalTo("forbidden")).body("code", equalTo("request.crossOrigin"))
    }

    @Test
    fun `todo metodo que muda algo vindo de outro site e recusado e nada muda`() {
        val cookie = loginCookie(newUser(users, hasher))
        val id = createHabit(cookie)
        val patch = WATER.replace("\"name\":\"Água\"", "\"name\":\"Invadido\",\"version\":0")

        asUser(cookie).from(evil).body(WATER).post("/api/habits").rejected()
        asUser(cookie).from(evil).body(patch).patch("/api/habits/$id").rejected()
        asUser(cookie).from(evil).body("""{"value":250,"steps":[]}""").put("/api/habits/$id/entries/$day").rejected()
        asUser(cookie).from(evil).header("Idempotency-Key", "k-${System.nanoTime()}").post("/api/habits/$id/entries/$day/increment").rejected()
        asUser(cookie).from(evil).delete("/api/habits/$id").rejected()
        asUser(cookie).from(evil).delete("/api/me/sessions").rejected()
        asUser(cookie).from(evil).post("/api/auth/logout").rejected()

        asUser(cookie).get("/api/habits").then().statusCode(200).body("$", hasSize<Any>(1)).body("[0].name", equalTo("Água"))
        asUser(cookie).get("/api/habits/$id/history?from=$day&to=$day").then().body("[0].value", org.hamcrest.Matchers.nullValue())
    }

    @Test
    fun `login disparado por outro site e recusado`() {
        val email = newUser(users, hasher)
        given().contentType(ContentType.JSON).from(evil).body("""{"email":"$email","password":"$PASSWORD"}""")
            .post("/api/auth/login").rejected()
    }

    @Test
    fun `origens parecidas com a do app sao recusadas`() {
        val cookie = loginCookie(newUser(users, hasher))
        listOf("null", "http://localhost:9999", "https://localhost:8081", "http://localhost:8081.site-malicioso.example", "http://localhost:8081/")
            .forEach { origin -> asUser(cookie).from(origin).body(WATER).post("/api/habits").rejected() }
    }

    @Test
    fun `pedido do proprio app passa`() {
        val cookie = loginCookie(newUser(users, hasher))
        asUser(cookie).from(app).header("Sec-Fetch-Site", "same-origin").body(WATER).post("/api/habits").then().statusCode(201)
    }

    /** Sem Origin e sem Sec-Fetch-Site não é navegador (curl, scripts, os outros testes): não há cookie alheio para abusar. */
    @Test
    fun `cliente fora do navegador, sem Origin, passa`() {
        val cookie = loginCookie(newUser(users, hasher))
        asUser(cookie).body(WATER).post("/api/habits").then().statusCode(201)
    }

    @Test
    fun `navegador avisando que o pedido e de outro site e recusado mesmo sem Origin`() {
        val cookie = loginCookie(newUser(users, hasher))
        listOf("cross-site", "same-site").forEach { site ->
            asUser(cookie).header("Sec-Fetch-Site", site).body(WATER).post("/api/habits").rejected()
        }
    }

    /** Leitura não muda nada, e o navegador não entrega a resposta ao outro site (não há CORS liberado). */
    @Test
    fun `leitura vinda de outro site nao e bloqueada aqui`() {
        val cookie = loginCookie(newUser(users, hasher))
        asUser(cookie).from(evil).get("/api/me").then().statusCode(200)
            .header("Access-Control-Allow-Origin", org.hamcrest.Matchers.nullValue())
    }
}
