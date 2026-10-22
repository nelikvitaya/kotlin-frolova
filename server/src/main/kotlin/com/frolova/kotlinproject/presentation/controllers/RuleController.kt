package com.frolova.kotlinproject.presentation.controllers

import com.frolova.kotlinproject.application.services.RuleService
import com.frolova.kotlinproject.core.entities.CleaningRule
import com.frolova.kotlinproject.presentation.dto.CreateRuleRequest
import com.frolova.kotlinproject.presentation.mappers.toResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.request.receive
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun Route.ruleRoutes(service: RuleService)
{
    route("/api/rules") {
        get {
            call.respond(withContext(Dispatchers.IO) { service.list().map(CleaningRule::toResponse) })
        }

        post {
            val request = call.receive<CreateRuleRequest>()
            val rule = withContext(Dispatchers.IO) {
                service.create(
                    request.zoneId, request.title, request.estimatedMinutes,
                    request.intervalDays, request.priority, request.startDate
                )
            }
            call.response.header(HttpHeaders.Location, "/api/rules/${rule.id}")
            call.respond(HttpStatusCode.Created, rule.toResponse())
        }

        get("/{ruleId}") {
            val id = call.longParameter("ruleId")
            call.respond(withContext(Dispatchers.IO) { service.get(id).toResponse() })
        }
    }
}
