package com.frolova.kotlinproject.presentation.controllers

import com.frolova.kotlinproject.application.services.TaskService
import com.frolova.kotlinproject.core.entities.CleaningTask
import com.frolova.kotlinproject.core.exceptions.ValidationException
import com.frolova.kotlinproject.presentation.dto.CreateTaskRequest
import com.frolova.kotlinproject.presentation.mappers.toResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.request.receive
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun Route.taskRoutes(taskService: TaskService)
{
    route("/api/tasks")
    {
        get {
            val date = call.request.queryParameters["date"]
                ?: throw ValidationException("Укажите date в формате YYYY-MM-DD")
            call.respond(withContext(Dispatchers.IO) { taskService.listByDate(date).map(CleaningTask::toResponse) })
        }

        post {
            val request = call.receive<CreateTaskRequest>()
            val task = withContext(Dispatchers.IO) {
                taskService.create(request.zoneId, request.title, request.plannedDate, request.estimatedMinutes)
            }
            call.response.header(HttpHeaders.Location, "/api/tasks/${task.id}")
            call.respond(HttpStatusCode.Created, task.toResponse())
        }

        get("/{taskId}") {
            val id = call.longParameter("taskId")
            call.respond(withContext(Dispatchers.IO) { taskService.get(id).toResponse() })
        }

        patch("/{taskId}/complete") {
            val id = call.longParameter("taskId")
            call.respond(withContext(Dispatchers.IO) { taskService.complete(id).toResponse() })
        }
    }
}
