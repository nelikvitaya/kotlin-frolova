package com.frolova.kotlinproject.presentation

import com.frolova.kotlinproject.application.services.PlanService
import com.frolova.kotlinproject.application.services.TaskService
import com.frolova.kotlinproject.application.services.RuleService
import com.frolova.kotlinproject.application.services.PlanningService
import com.frolova.kotlinproject.core.exceptions.AppException
import com.frolova.kotlinproject.core.exceptions.ConflictException
import com.frolova.kotlinproject.core.exceptions.NotFoundException
import com.frolova.kotlinproject.core.exceptions.ValidationException
import com.frolova.kotlinproject.presentation.controllers.planRoutes
import com.frolova.kotlinproject.presentation.controllers.taskRoutes
import com.frolova.kotlinproject.presentation.controllers.ruleRoutes
import com.frolova.kotlinproject.presentation.controllers.planningRoutes
import com.frolova.kotlinproject.presentation.dto.ErrorResponse
import com.frolova.kotlinproject.presentation.dto.HealthResponse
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory
import io.ktor.server.plugins.swagger.swaggerUI

fun Application.configureApi(
    planService: PlanService,
    taskService: TaskService,
    ruleService: RuleService,
    planningService: PlanningService,
    ready: () -> Boolean = { true }
)
{
    val logger = LoggerFactory.getLogger("KotlinProjectApi")

    install(ContentNegotiation)
    {
        json(Json { ignoreUnknownKeys = false })
    }
    install(CallLogging)
    install(StatusPages)
    {
        exception<AppException>
        {
            call, error ->
            val (status, code) = when (error)
            {
                is ValidationException -> HttpStatusCode.BadRequest to "VALIDATION_ERROR"
                is NotFoundException -> HttpStatusCode.NotFound to "NOT_FOUND"
                is ConflictException -> HttpStatusCode.Conflict to "CONFLICT"
            }
            call.respond(status, ErrorResponse(code, error.message ?: code))
        }

        exception<BadRequestException>
        {
            call, _ ->
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("BAD_REQUEST", "not correct JSON"))
        }

        exception<SerializationException>
        {
            call, _ ->
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("BAD_REQUEST", "not correct JSON"))
        }

        exception<Throwable>
        {
            call, error ->
            logger.error("unexpected API error", error)
            call.respond(HttpStatusCode.InternalServerError, ErrorResponse("INTERNAL_ERROR", "internal error od server"))
        }
    }

    routing{
        swaggerUI(
            path = "swagger",
            swaggerFile = "openapi/documentation.yaml"
        )

        get("/health")
        {
            if (withContext(Dispatchers.IO) {
                ready()
            }) call.respond(HealthResponse("UP"))
            else
                call.respond(HttpStatusCode.ServiceUnavailable, HealthResponse("DOWN"))
        }

        planRoutes(planService)
        taskRoutes(taskService)
        ruleRoutes(ruleService)
        planningRoutes(planningService)
    }
}
