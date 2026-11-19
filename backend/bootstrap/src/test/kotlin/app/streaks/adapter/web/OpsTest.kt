package app.streaks.adapter.web

import app.streaks.application.port.PasswordHasher
import app.streaks.application.port.UserRepository
import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import jakarta.inject.Inject
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.equalTo
import kotlin.test.Test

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
}
