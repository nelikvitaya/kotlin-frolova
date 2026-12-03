package com.frolova.kotlinproject.presentation

import com.frolova.kotlinproject.core.exceptions.AppException
import com.frolova.kotlinproject.core.exceptions.ConflictException
import com.frolova.kotlinproject.core.exceptions.DependencyTimeoutException
import com.frolova.kotlinproject.core.exceptions.DependencyUnavailableException
import com.frolova.kotlinproject.core.exceptions.NotFoundException
import com.frolova.kotlinproject.core.exceptions.ValidationException
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.r2dbc.spi.R2dbcException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory

@Serializable
data class ErrorResponse(
    val code: String,
    val message: String,
)

@Serializable
data class HealthResponse(
    val status: String,
)

fun Application.configureHttp(ready: suspend () -> Boolean) {
    val logger = LoggerFactory.getLogger("Api")
    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = false }) }
    install(CallLogging)
    install(StatusPages) {
        exception<Throwable> { call, error ->
            if (error is CancellationException) throw error
            val status =
                when (error) {
                    is ValidationException, is BadRequestException, is SerializationException -> HttpStatusCode.BadRequest
                    is NotFoundException -> HttpStatusCode.NotFound
                    is ConflictException -> HttpStatusCode.Conflict
                    is DependencyTimeoutException -> HttpStatusCode.GatewayTimeout
                    is DependencyUnavailableException -> HttpStatusCode.ServiceUnavailable
                    is R2dbcException ->
                        when (error.sqlState) {
                            "23505" -> HttpStatusCode.Conflict
                            "23514", "22001", "22003" -> HttpStatusCode.BadRequest
                            else -> HttpStatusCode.ServiceUnavailable
                        }
                    else -> HttpStatusCode.InternalServerError
                }
            if (status.value >= 500) logger.error("Request failed with status {}", status.value, error)
            val code =
                when (status) {
                    HttpStatusCode.BadRequest -> "VALIDATION_ERROR"
                    HttpStatusCode.NotFound -> "NOT_FOUND"
                    HttpStatusCode.Conflict -> "CONFLICT"
                    HttpStatusCode.GatewayTimeout -> "DEPENDENCY_TIMEOUT"
                    HttpStatusCode.ServiceUnavailable -> "DEPENDENCY_UNAVAILABLE"
                    else -> "INTERNAL_ERROR"
                }
            val message =
                when (error) {
                    is AppException -> error.message ?: code
                    is BadRequestException, is SerializationException -> "Invalid JSON or request parameters"
                    is R2dbcException -> if (status == HttpStatusCode.Conflict) "Object already exists" else "Database operation failed"
                    else -> "Internal server error"
                }
            call.respond(status, ErrorResponse(code, message))
        }
    }
    routing {
        get("/live") { call.respond(HealthResponse("UP")) }
        get("/health") {
            val available =
                try {
                    withTimeout(4000) { ready() }
                } catch (error: Exception) {
                    if (error is CancellationException && error !is kotlinx.coroutines.TimeoutCancellationException) throw error
                    false
                }
            call.respond(if (available) HttpStatusCode.OK else HttpStatusCode.ServiceUnavailable, HealthResponse(if (available) "UP" else "DOWN"))
        }
    }
}
