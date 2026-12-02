package app.streaks.adapter.web

import app.streaks.application.user.PasswordHasher
import app.streaks.application.user.UserRepository
import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import jakarta.inject.Inject
import java.nio.file.Path
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.equalTo

@QuarkusTest
class OpsTest {
    @Inject lateinit var users: UserRepository
    @Inject lateinit var hasher: PasswordHasher

    @Test
    fun `readiness inclui o banco`() {
        given().get("/q/health/ready").then().statusCode(200)
            .body("status", equalTo("UP"))
            .body(containsString("Database connections health check"))
    }

    @Test
    fun `metricas prometheus`() {
        given().get("/q/health/live").then().statusCode(200)
        given().get("/q/metrics").then().statusCode(200).body(containsString("http_server_requests"))
    }

    @Test
    fun `whoami mostra o pod`() {
        val cookie = loginCookie(newUser(users, hasher))
        asUser(cookie).get("/api/whoami").then().statusCode(200).body("pod", equalTo("local"))
    }

    /** O contrato sai num arquivo do build (o front gera os tipos dele), não de um endpoint público. */
    @Test
    fun `openapi gravado no build publica os estados do dia e os modos da meta`() {
        val contract = Path.of("target/openapi/openapi.json").readText()
        listOf("\"TODAY_PENDING\"", "\"AT_MOST\"", "\"EVERY_N\"", "\"QUANTITATIVE\"").forEach {
            assertTrue(contract.contains(it), "faltou $it no openapi.json")
        }
    }

    /** Fora do dev não há painel nem mapa da API: o perfil de teste roda com a mesma config da produção. */
    @Test
    fun `sem painel admin nem mapa da api`() {
        listOf("/admin", "/api/admin", "/q/openapi", "/q/swagger-ui", "/q/dev-ui").forEach { path ->
            assertEquals(404, given().get(path).statusCode, path)
        }
    }

    /** A API devolve só JSON pessoal: nada de cache, nada de interpretar como outra coisa, nada de iframe. */
    @Test
    fun `respostas da api tem cabecalhos de seguranca e nao ficam em cache`() {
        val cookie = loginCookie(newUser(users, hasher))
        listOf(asUser(cookie).get("/api/me"), given().get("/api/today")).forEach { response ->
            response.then()
                .header("X-Content-Type-Options", "nosniff")
                .header("Cache-Control", "no-store")
                .header("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'")
                .header("Referrer-Policy", "no-referrer")
        }
    }
}
