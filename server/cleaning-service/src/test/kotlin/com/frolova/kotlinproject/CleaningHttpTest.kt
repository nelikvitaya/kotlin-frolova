package com.frolova.kotlinproject

import com.frolova.kotlinproject.presentation.configureHttp
import com.frolova.kotlinproject.presentation.controllers.planningRoutes
import com.frolova.kotlinproject.presentation.controllers.ruleRoutes
import com.frolova.kotlinproject.presentation.controllers.taskRoutes
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals

class CleaningHttpTest {
    @Test
    fun `task routes preserve validation creation and completion responses`() =
        testApplication {
            val fixture = CleaningFixture()
            application {
                configureHttp { true }
                routing {
                    taskRoutes(fixture.tasks)
                    ruleRoutes(fixture.rules)
                    planningRoutes(fixture.planning)
                }
            }
            assertEquals(
                HttpStatusCode.BadRequest,
                client
                    .post("/api/tasks") {
                        contentType(ContentType.Application.Json)
                        setBody("""{"zoneId":1,"title":"Dust","plannedDate":"2026-10-22","estimatedMinutes":0}""")
                    }.status,
            )
            assertEquals(
                HttpStatusCode.Created,
                client
                    .post("/api/tasks") {
                        contentType(ContentType.Application.Json)
                        setBody("""{"zoneId":1,"title":"Dust","plannedDate":"2026-10-22","estimatedMinutes":15}""")
                    }.status,
            )
            assertEquals(HttpStatusCode.OK, client.patch("/api/tasks/1/complete").status)
            assertEquals(HttpStatusCode.Conflict, client.patch("/api/tasks/1/complete").status)
            assertEquals(HttpStatusCode.NotFound, client.get("/api/rules/999").status)
        }
}
