package app.streaks.adapter.web.error

import app.streaks.domain.shared.DomainError
import app.streaks.domain.shared.ErrorCode
import com.fasterxml.jackson.core.JsonParseException
import com.fasterxml.jackson.core.JsonProcessingException
import com.fasterxml.jackson.databind.exc.MismatchedInputException
import jakarta.ws.rs.WebApplicationException
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response
import org.jboss.resteasy.reactive.server.ServerExceptionMapper

class ErrorMapper {

    @ServerExceptionMapper
    fun domain(e: DomainError): Response = when (e) {
        is DomainError.NotFound -> error(404, "not_found", ErrorCode.NOT_FOUND, e.message!!)
        is DomainError.Invalid -> error(422, "invalid", e.code, e.reason, e.field)
        is DomainError.Conflict -> error(409, "conflict", ErrorCode.HABIT_VERSION_CONFLICT, e.reason)
        is DomainError.FutureDate -> error(422, "future_date", ErrorCode.ENTRY_FUTURE_DATE, e.message!!, "date")
        DomainError.Unauthorized -> error(401, "unauthorized", ErrorCode.AUTH_INVALID_CREDENTIALS, "invalid credentials")
        is DomainError.TooManyAttempts -> Response.fromResponse(error(429, "too_many_attempts", ErrorCode.AUTH_TOO_MANY_ATTEMPTS, "too many attempts"))
            .header("Retry-After", e.retryAfterSeconds).build()
    }

    /** Só erros de LEITURA do corpo viram 422; falha ao serializar a resposta é erro do servidor (500). */
    @ServerExceptionMapper
    fun mismatched(e: MismatchedInputException): Response = error(422, "invalid", ErrorCode.REQUEST_MALFORMED, e.originalMessage ?: "invalid JSON body")

    @ServerExceptionMapper
    fun unparsable(e: JsonParseException): Response = error(422, "invalid", ErrorCode.REQUEST_MALFORMED, e.originalMessage ?: "malformed JSON")

    /** O Quarkus embrulha erros de leitura do corpo num 400; viram 422 como os demais erros de validação. */
    @ServerExceptionMapper
    fun web(e: WebApplicationException): Response {
        val cause = generateSequence(e.cause) { it.cause }
            .firstOrNull { it is JsonParseException || it is MismatchedInputException } as JsonProcessingException?
        return if (cause != null) error(422, "invalid", ErrorCode.REQUEST_MALFORMED, cause.originalMessage ?: "malformed JSON")
        else e.response
    }

    private fun error(status: Int, error: String, code: String, message: String, field: String? = null): Response =
        errorResponse(status, error, code, message, field)
}

/** A resposta de erro no formato de sempre (`ErrorDto`), para quem recusa o pedido fora dos mapeadores. */
internal fun errorResponse(status: Int, error: String, code: String, message: String, field: String? = null): Response =
    Response.status(status).type(MediaType.APPLICATION_JSON).entity(ErrorDto(error, code, field, message)).build()
