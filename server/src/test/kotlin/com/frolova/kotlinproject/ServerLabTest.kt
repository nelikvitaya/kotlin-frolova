package com.frolova.kotlinproject

import com.frolova.kotlinproject.core.exceptions.ConflictException
import com.frolova.kotlinproject.core.exceptions.NotFoundException
import com.frolova.kotlinproject.core.exceptions.ValidationException
import com.frolova.kotlinproject.presentation.configureApi
import com.frolova.kotlinproject.core.valueobjects.statuses.TaskStatus
import io.mockk.verify
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ServerLabTest {
    @Test
    fun `generation respects priority budget and carries skipped rules forward`() {
        val fixture = ServerLabFixture(zoneName = "Плита")
        val plan = fixture.plan
        val zone = plan.createZone(plan.createRoom(fixture.roomName).id, fixture.zoneName)
        val taskRepository = fixture.taskRepository
        val rules = fixture.rules
        val planning = fixture.planning

        val low = rules.create(zone.id, "Протереть плиту", 20, 7, 1, "2026-10-22")
        val high = rules.create(zone.id, "Вымыть плиту", 30, 7, 5, "2026-10-22")
        assertFailsWith<ValidationException> { rules.create(zone.id, "Неверно", 20, 0, 1, "2026-10-22") }
        assertFailsWith<ValidationException> { planning.generate("2026-10-22", 0) }

        val first = planning.generate("2026-10-22", 30)
        assertEquals(listOf("Вымыть плиту"), first.createdTasks.map { it.title })
        assertEquals(listOf(low.id), first.skippedRules.map { it.id })
        assertEquals(30, first.scheduledMinutes)
        assertEquals("2026-10-29", rules.get(high.id).nextDueDate.toString())
        assertEquals("2026-10-22", rules.get(low.id).nextDueDate.toString())

        assertTrue(planning.generate("2026-10-22", 30).createdTasks.isEmpty())
        val nextDay = planning.generate("2026-10-23", 30)
        assertEquals(listOf("Протереть плиту"), nextDay.createdTasks.map { it.title })
        assertEquals(2, taskRepository.listByDate(LocalDate.parse("2026-10-22")).size +
                taskRepository.listByDate(LocalDate.parse("2026-10-23")).size)
    }

    @Test
    fun `room and task validation belong to services`() {
        val fixture = ServerLabFixture()
        val plan = fixture.plan
        val tasks = fixture.tasks

        assertEquals("Кухня", plan.createRoom("  ${fixture.roomName}  ").name)
        assertFailsWith<ValidationException> { plan.createRoom("   ") }
        verify(exactly = 1) { fixture.planRepository.createRoom(fixture.roomName) }
        verify(exactly = 0) { fixture.planRepository.createRoom("   ") }
        assertFailsWith<NotFoundException> { plan.createZone(999, "Стол") }
        assertFailsWith<NotFoundException> { tasks.create(999, "Протереть", "2026-10-22", 15) }

        val zone = plan.createZone(1, fixture.zoneName)
        assertFailsWith<ValidationException> { tasks.create(zone.id, "Протереть", "завтра", 15) }
        assertFailsWith<ValidationException> { tasks.create(zone.id, "Протереть", "2026-10-22", 0) }
    }

    @Test
    fun `task is completed once and remains in its daily plan`() {
        val fixture = ServerLabFixture()
        val plan = fixture.plan
        val tasks = fixture.tasks
        val room = plan.createRoom(fixture.roomName)
        val zone = plan.createZone(room.id, fixture.zoneName)
        val task = tasks.create(zone.id, fixture.taskTitle, fixture.date, 15)

        assertEquals(TaskStatus.PLANNED, task.status)
        assertEquals(TaskStatus.DONE, tasks.complete(task.id).status)
        assertFailsWith<ConflictException> { tasks.complete(task.id) }
        assertEquals(TaskStatus.DONE, tasks.listByDate("2026-10-22").single().status)
    }

    @Test
    fun `HTTP gives creation success validation error and duplicate completion conflict`() = testApplication {
        val fixture = ServerLabFixture()
        application { configureApi(fixture.plan, fixture.tasks, fixture.rules, fixture.planning) }

        val room = client.post("/api/rooms") {
            contentType(ContentType.Application.Json)
            setBody("""{"name":"${fixture.roomName}"}""")
        }
        assertEquals(HttpStatusCode.Created, room.status)
        assertTrue(room.headers["Location"]!!.endsWith("/api/rooms/1"))
        assertEquals(HttpStatusCode.OK, client.get(room.headers["Location"]!!).status)

        val malformed = client.post("/api/rooms") {
            contentType(ContentType.Application.Json)
            setBody("{")
        }
        assertEquals(HttpStatusCode.BadRequest, malformed.status)

        val zone = client.post("/api/rooms/1/zones") {
            contentType(ContentType.Application.Json)
            setBody("""{"name":"${fixture.zoneName}"}""")
        }
        assertEquals(HttpStatusCode.Created, zone.status)
        assertEquals(HttpStatusCode.NotFound, client.get("/api/rooms/1/zones/999").status)

        val badTask = client.post("/api/tasks") {
            contentType(ContentType.Application.Json)
            setBody("""{"zoneId":1,"title":"Пыль","plannedDate":"2026-10-22","estimatedMinutes":0}""")
        }
        assertEquals(HttpStatusCode.BadRequest, badTask.status)

        val task = client.post("/api/tasks") {
            contentType(ContentType.Application.Json)
            setBody("""{"zoneId":1,"title":"${fixture.taskTitle}","plannedDate":"${fixture.date}","estimatedMinutes":15}""")
        }
        assertEquals(HttpStatusCode.Created, task.status)
        assertEquals(HttpStatusCode.OK, client.get("/api/tasks?date=2026-10-22").status)
        assertEquals(HttpStatusCode.OK, client.patch("/api/tasks/1/complete").status)
        assertEquals(HttpStatusCode.Conflict, client.patch("/api/tasks/1/complete").status)

        val rule = client.post("/api/rules") {
            contentType(ContentType.Application.Json)
            setBody("""{"zoneId":1,"title":"Помыть раковину","estimatedMinutes":20,"intervalDays":7,"priority":5,"startDate":"2026-10-22"}""")
        }
        assertEquals(HttpStatusCode.Created, rule.status)
        val generated = client.post("/api/plans/generate") {
            contentType(ContentType.Application.Json)
            setBody("""{"date":"2026-10-22","budgetMinutes":60}""")
        }
        assertEquals(HttpStatusCode.OK, generated.status)
        assertEquals(HttpStatusCode.OK, client.get("/api/rules/1").status)
    }
}
