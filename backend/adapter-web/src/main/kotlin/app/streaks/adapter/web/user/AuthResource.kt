package app.streaks.adapter.web.user

import app.streaks.adapter.web.security.JwtTokenIssuer
import app.streaks.application.user.Login
import app.streaks.application.user.Logout
import app.streaks.application.user.SessionPolicy
import app.streaks.domain.shared.SessionId
import app.streaks.domain.shared.UserId
import jakarta.annotation.security.PermitAll
import jakarta.ws.rs.Consumes
import jakarta.ws.rs.POST
import jakarta.ws.rs.Path
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.NewCookie
import jakarta.ws.rs.core.Response
import java.util.UUID
import org.eclipse.microprofile.config.inject.ConfigProperty
import org.eclipse.microprofile.jwt.JsonWebToken

@Path("/api/auth")
@PermitAll
class AuthResource(
    private val login: Login,
    private val logout: Logout,
    private val jwt: JsonWebToken,
    @param:ConfigProperty(name = "streaks.cookie.secure", defaultValue = "true") private val secure: Boolean,
) {
    @POST
    @Path("/login")
    @Consumes(MediaType.APPLICATION_JSON)
    fun login(body: LoginRequest): Response =
        Response.noContent().cookie(cookie(login(body.email, body.password), MAX_AGE)).build()

    /** Encerra a sessão deste aparelho (se ainda estiver aberta) e apaga o cookie. Os outros aparelhos seguem. */
    @POST
    @Path("/logout")
    fun logout(): Response {
        val subject = jwt.subject
        val session = jwt.getClaim<String>(JwtTokenIssuer.SESSION_CLAIM)
        if (subject != null && session != null) logout(UserId(UUID.fromString(subject)), SessionId(UUID.fromString(session)))
        return Response.noContent().cookie(cookie("", 0)).build()
    }

    private fun cookie(value: String, maxAge: Int): NewCookie = tokenCookie(value, maxAge, secure)

    companion object {
        const val COOKIE = "streaks_token"
        val MAX_AGE = SessionPolicy.TTL.seconds.toInt()

        fun tokenCookie(value: String, maxAge: Int, secure: Boolean): NewCookie = NewCookie.Builder(COOKIE)
            .value(value).path("/").httpOnly(true).secure(secure).sameSite(NewCookie.SameSite.LAX).maxAge(maxAge).build()
    }
}
