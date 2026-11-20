package app.streaks.adapter.web.user

import app.streaks.application.user.Login
import jakarta.annotation.security.PermitAll
import jakarta.ws.rs.Consumes
import jakarta.ws.rs.POST
import jakarta.ws.rs.Path
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.NewCookie
import jakarta.ws.rs.core.Response
import org.eclipse.microprofile.config.inject.ConfigProperty

@Path("/api/auth")
@PermitAll
class AuthResource(
    private val login: Login,
    @param:ConfigProperty(name = "streaks.cookie.secure", defaultValue = "true") private val secure: Boolean,
) {
    @POST
    @Path("/login")
    @Consumes(MediaType.APPLICATION_JSON)
    fun login(body: LoginRequest): Response =
        Response.noContent().cookie(cookie(login(body.email, body.password), MAX_AGE)).build()

    @POST
    @Path("/logout")
    fun logout(): Response = Response.noContent().cookie(cookie("", 0)).build()

    private fun cookie(value: String, maxAge: Int): NewCookie = tokenCookie(value, maxAge, secure)

    companion object {
        const val COOKIE = "streaks_token"
        const val MAX_AGE = 12 * 60 * 60

        fun tokenCookie(value: String, maxAge: Int, secure: Boolean): NewCookie = NewCookie.Builder(COOKIE)
            .value(value).path("/").httpOnly(true).secure(secure).sameSite(NewCookie.SameSite.LAX).maxAge(maxAge).build()
    }
}
