package app.streaks.adapter.web

import app.streaks.application.user.PasswordHasher
import app.streaks.application.user.UserRepository
import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import jakarta.inject.Inject
import kotlin.test.Test
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.equalTo

@QuarkusTest
class AuthApiTest {
    @Inject lateinit var users: UserRepository
    @Inject lateinit var hasher: PasswordHasher

    @Test
    fun `login correto devolve cookie HttpOnly`() {
        val email = newUser(users, hasher)
        given().contentType(ContentType.JSON).body("""{"email":"$email","password":"$PASSWORD"}""")
            .post("/api/auth/login")
            .then().statusCode(204)
            .header("Set-Cookie", containsString("streaks_token="))
            .header("Set-Cookie", containsString("HttpOnly"))
            .header("Set-Cookie", containsString("SameSite=Lax"))
    }

    @Test
    fun `senha errada devolve 401`() {
        val email = newUser(users, hasher)
        given().contentType(ContentType.JSON).body("""{"email":"$email","password":"errada-errada"}""")
            .post("/api/auth/login")
            .then().statusCode(401).body("error", equalTo("unauthorized")).body("code", equalTo("auth.invalidCredentials"))
    }

    @Test
    fun `sem cookie nao entra`() {
        given().get("/api/today").then().statusCode(401)
    }

    @Test
    fun `cookie valido entra e logout apaga o cookie`() {
        val cookie = loginCookie(newUser(users, hasher))
        asUser(cookie).get("/api/me").then().statusCode(200).body("timezone", equalTo("America/Sao_Paulo"))
        asUser(cookie).post("/api/auth/logout").then().statusCode(204)
            .header("Set-Cookie", containsString("Max-Age=0"))
    }

    @Test
    fun `token na segunda metade da vida e renovado`() {
        val cookie = loginCookie(newUser(users, hasher))
        val id: String = asUser(cookie).get("/api/me").then().extract().path("id")
        val now = java.time.Instant.now()
        val old = io.smallrye.jwt.build.Jwt.issuer("streaks").subject(id).claim("sid", sessionOf(cookie))
            .issuedAt(now.minusSeconds(7 * 3600)).expiresAt(now.plusSeconds(5 * 3600)).sign()
        asUser(old).get("/api/me").then().statusCode(200)
            .header("Set-Cookie", containsString("streaks_token="))
        val fresh = asUser(cookie).get("/api/me").then().statusCode(200).extract().header("Set-Cookie")
        kotlin.test.assertNull(fresh)
    }

    @Test
    fun `configuracoes do usuario`() {
        val cookie = loginCookie(newUser(users, hasher))
        asUser(cookie).body("""{"weekStart":"SUNDAY"}""").patch("/api/me/settings")
            .then().statusCode(200).body("weekStart", equalTo("SUNDAY"))
        asUser(cookie).body("""{"timezone":"Marte/Base"}""").patch("/api/me/settings")
            .then().statusCode(422).body("field", equalTo("timezone")).body("code", equalTo("settings.timezone.unknown"))
    }

    private fun loginRequest(email: String, password: String = PASSWORD) =
        given().contentType(ContentType.JSON).body("""{"email":"$email","password":"$password"}""")

    @Test
    fun `sair invalida o token mesmo que alguem o tenha copiado`() {
        val cookie = loginCookie(newUser(users, hasher))
        asUser(cookie).post("/api/auth/logout").then().statusCode(204)
        asUser(cookie).get("/api/me").then().statusCode(401)
    }

    @Test
    fun `sair num aparelho nao derruba o outro`() {
        val email = newUser(users, hasher)
        val phone = loginCookie(email)
        val laptop = loginCookie(email)
        asUser(phone).post("/api/auth/logout").then().statusCode(204)
        asUser(phone).get("/api/me").then().statusCode(401)
        asUser(laptop).get("/api/me").then().statusCode(200)
    }

    @Test
    fun `sair de todos os aparelhos derruba todas as sessoes`() {
        val email = newUser(users, hasher)
        val phone = loginCookie(email)
        val laptop = loginCookie(email)
        asUser(laptop).delete("/api/me/sessions").then().statusCode(204).header("Set-Cookie", containsString("Max-Age=0"))
        asUser(phone).get("/api/me").then().statusCode(401)
        asUser(laptop).get("/api/me").then().statusCode(401)
    }

    @Test
    fun `cookie de sessao encerrada nao impede entrar de novo`() {
        val email = newUser(users, hasher)
        val dead = loginCookie(email)
        asUser(dead).post("/api/auth/logout").then().statusCode(204)
        loginRequest(email).cookie("streaks_token", dead).post("/api/auth/login").then().statusCode(204)
    }

    @Test
    fun `toda rota autenticada exige sessao ativa, nao so token valido`() {
        val cookie = loginCookie(newUser(users, hasher))
        asUser(cookie).post("/api/auth/logout").then().statusCode(204)
        asUser(cookie).get("/api/whoami").then().statusCode(401)
    }

    @Test
    fun `token sem sessao, de antes desta versao, nao entra`() {
        val cookie = loginCookie(newUser(users, hasher))
        val id: String = asUser(cookie).get("/api/me").then().extract().path("id")
        val legacy = io.smallrye.jwt.build.Jwt.issuer("streaks").subject(id).expiresIn(3600).sign()
        asUser(legacy).get("/api/me").then().statusCode(401)
    }

    @Test
    fun `cinco senhas erradas bloqueiam o e-mail com 429, ate com a senha certa`() {
        val email = newUser(users, hasher)
        repeat(5) { loginRequest(email, "errada-errada").post("/api/auth/login").then().statusCode(401) }
        loginRequest(email).post("/api/auth/login").then().statusCode(429)
            .header("Retry-After", "900").body("code", equalTo("auth.tooManyAttempts"))
    }

    @Test
    fun `e-mail sem conta da o mesmo 401 e e bloqueado igual`() {
        val ghost = "fantasma-${java.util.UUID.randomUUID()}@streaks.local"
        repeat(5) {
            loginRequest(ghost).post("/api/auth/login").then().statusCode(401).body("code", equalTo("auth.invalidCredentials"))
        }
        loginRequest(ghost).post("/api/auth/login").then().statusCode(429)
    }
}
