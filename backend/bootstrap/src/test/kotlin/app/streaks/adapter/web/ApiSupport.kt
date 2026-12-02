package app.streaks.adapter.web

import app.streaks.application.user.PasswordHasher
import app.streaks.application.user.UserRepository
import app.streaks.domain.shared.UserId
import app.streaks.domain.user.User
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import io.restassured.specification.RequestSpecification
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

const val PASSWORD = "uma-senha-bem-longa"
val SAO_PAULO: ZoneId = ZoneId.of("America/Sao_Paulo")

fun todaySp(): LocalDate = LocalDate.now(SAO_PAULO)

/** Cria um usuário novo e devolve o e-mail. */
fun newUser(users: UserRepository, hasher: PasswordHasher): String {
    val email = "api-${UUID.randomUUID()}@streaks.local"
    users.insert(User(UserId(UUID.randomUUID()), email, hasher.hash(PASSWORD), SAO_PAULO, DayOfWeek.MONDAY))
    return email
}

fun loginCookie(email: String): String =
    given().contentType(ContentType.JSON).body("""{"email":"$email","password":"$PASSWORD"}""")
        .post("/api/auth/login").then().statusCode(204).extract().cookie("streaks_token")

/** O id da sessão (claim `sid`) gravado no token do cookie. */
fun sessionOf(cookie: String): String {
    val payload = String(java.util.Base64.getUrlDecoder().decode(cookie.split(".")[1]))
    return Regex("\"sid\"\\s*:\\s*\"([^\"]+)\"").find(payload)!!.groupValues[1]
}

fun asUser(cookie: String): RequestSpecification = given().cookie("streaks_token", cookie).contentType(ContentType.JSON)

const val WATER = """{"name":"Água","icon":"drop","color":"#3b82f6","category":"saúde","kind":"QUANTITATIVE",
  "schedule":{"type":"DAILY"},"goal":{"target":2000,"unit":"ml","increment":250,"mode":"REACH"}}"""

fun createHabit(cookie: String, body: String = WATER): String =
    asUser(cookie).body(body).post("/api/habits").then().statusCode(201).extract().path("id")
