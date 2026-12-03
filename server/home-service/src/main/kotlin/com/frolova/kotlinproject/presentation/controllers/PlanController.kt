package com.frolova.kotlinproject.presentation.controllers

import com.frolova.kotlinproject.application.services.PlanService
import com.frolova.kotlinproject.core.entities.Room
import com.frolova.kotlinproject.core.entities.Zone
import com.frolova.kotlinproject.presentation.dto.NameRequest
import com.frolova.kotlinproject.presentation.mappers.toResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route

fun Route.planRoutes(planService: PlanService) {
    route("/api/rooms") {
        get {
            call.respond(planService.listRooms().map(Room::toResponse))
        }

        post {
            val request = call.receive<NameRequest>()
            val room = planService.createRoom(request.name)
            call.response.header(HttpHeaders.Location, "/api/rooms/${room.id}")
            call.respond(HttpStatusCode.Created, room.toResponse())
        }

        get("/{roomId}") {
            val roomId = call.longParameter("roomId")
            call.respond(planService.getRoom(roomId).toResponse())
        }

        route("/{roomId}/zones") {
            get {
                val roomId = call.longParameter("roomId")
                call.respond(planService.listZones(roomId).map(Zone::toResponse))
            }

            post {
                val roomId = call.longParameter("roomId")
                val request = call.receive<NameRequest>()
                val zone = planService.createZone(roomId, request.name)
                call.response.header(HttpHeaders.Location, "/api/rooms/$roomId/zones/${zone.id}")
                call.respond(HttpStatusCode.Created, zone.toResponse())
            }

            get("/{zoneId}") {
                val roomId = call.longParameter("roomId")
                val zoneId = call.longParameter("zoneId")
                call.respond(planService.getZone(roomId, zoneId).toResponse())
            }
        }
    }
}
