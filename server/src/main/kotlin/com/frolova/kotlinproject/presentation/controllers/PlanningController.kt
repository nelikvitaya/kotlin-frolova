package com.frolova.kotlinproject.presentation.controllers

import com.frolova.kotlinproject.application.services.PlanningService
import com.frolova.kotlinproject.presentation.dto.GeneratePlanRequest
import com.frolova.kotlinproject.presentation.mappers.toResponse
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun Route.planningRoutes(service: PlanningService)
{
    post("/api/plans/generate")
    {
        val request = call.receive<GeneratePlanRequest>()
        call.respond(withContext(Dispatchers.IO) {
            service.generate(request.date, request.budgetMinutes).toResponse()
        })
    }
}
