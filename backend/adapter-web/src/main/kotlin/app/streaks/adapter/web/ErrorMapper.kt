package app.streaks.adapter.web

import app.streaks.domain.habit.DomainError
import com.fasterxml.jackson.core.JsonParseException
import com.fasterxml.jackson.core.JsonProcessingException
import jakarta.ws.rs.WebApplicationException
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response
import org.jboss.resteasy.reactive.server.ServerExceptionMapper

class ErrorMapper {

    @ServerExceptionMapper
    fun domain(e: DomainError): Response = when (e) {
        is DomainError.NotFound -> error(404, "not_found", e.message!!)
        is DomainError.Invalid -> error(422, "invalid", e.reason, e.field)
        is DomainError.Conflict -> error(409, "conflict", e.reason)
        is DomainError.FutureDate -> error(422, "future_date", e.message!!)
        DomainError.Unauthorized -> error(401, "unauthorized", "invalid credentials")
    }

    @ServerExceptionMapper
    fun malformed(e: JsonProcessingException): Response = error(422, "invalid", e.originalMessage ?: "malformed JSON")

    @ServerExceptionMapper
    fun unparsable(e: JsonParseException): Response = error(422, "invalid", e.originalMessage ?: "malformed JSON")

    /** O Quarkus embrulha erros de leitura do corpo num 400; viram 422 como os demais erros de validação. */
    @ServerExceptionMapper
    fun web(e: WebApplicationException): Response {
        val cause = generateSequence(e.cause) { it.cause }.firstOrNull { it is JsonProcessingException }
        return if (cause != null) error(422, "invalid", (cause as JsonProcessingException).originalMessage ?: "malformed JSON")
        else e.response
    }

    private fun error(status: Int, code: String, message: String, field: String? = null): Response =
        Response.status(status).type(MediaType.APPLICATION_JSON).entity(ErrorDto(code, field, message)).build()
}
