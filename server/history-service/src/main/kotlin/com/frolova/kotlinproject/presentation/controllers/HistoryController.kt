package com.frolova.kotlinproject.presentation.controllers

import com.frolova.kotlinproject.application.services.HistoryService
import com.frolova.kotlinproject.core.exceptions.ValidationException
import com.frolova.kotlinproject.presentation.mappers.toResponse
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import java.time.LocalDate
import java.time.ZoneOffset

fun Route.historyRoutes(service: HistoryService) {
    get("/api/history") {
        val parameters = call.request.queryParameters
        val today = LocalDate.now(ZoneOffset.UTC).toString()
        val limit = parameters["limit"]?.let { it.toIntOrNull() ?: throw ValidationException("limit must be an integer") } ?: 50
        val offset = parameters["offset"]?.let { it.toIntOrNull() ?: throw ValidationException("offset must be an integer") } ?: 0
        call.respond(service.list(parameters["from"] ?: today, parameters["to"] ?: today, limit, offset).map { it.toResponse() })
    }
    get("/api/statistics") {
        val parameters = call.request.queryParameters
        val today = LocalDate.now(ZoneOffset.UTC).toString()
        call.respond(service.statistics(parameters["from"] ?: today, parameters["to"] ?: today).toResponse())
    }
}
