package com.frolova.kotlinproject

import com.frolova.kotlinproject.core.exceptions.ConflictException
import com.frolova.kotlinproject.core.exceptions.NotFoundException
import com.frolova.kotlinproject.core.exceptions.ValidationException
import com.frolova.kotlinproject.presentation.configureApi
import com.frolova.kotlinproject.application.ports.out.PlanRepository
import com.frolova.kotlinproject.application.services.PlanService
import com.frolova.kotlinproject.core.entities.Room
import com.frolova.kotlinproject.core.entities.Zone
import com.frolova.kotlinproject.core.entities.CleaningTask
import com.frolova.kotlinproject.core.entities.CleaningRule
import com.frolova.kotlinproject.application.ports.out.TaskRepository
import com.frolova.kotlinproject.application.ports.out.RuleRepository
import com.frolova.kotlinproject.application.ports.out.GenerationRepository
import com.frolova.kotlinproject.application.ports.out.GenerationSessionRepository
import com.frolova.kotlinproject.application.services.TaskService
import com.frolova.kotlinproject.application.services.RuleService
import com.frolova.kotlinproject.application.services.PlanningService
import com.frolova.kotlinproject.core.valueobjects.statuses.TaskStatus
import com.frolova.kotlinproject.core.valueobjects.EstimatedMinutes
import com.frolova.kotlinproject.core.valueobjects.RepeatIntervalDays
import com.frolova.kotlinproject.core.valueobjects.CleaningPriority
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ServerLabTest {
    @Test
    fun `generation respects priority budget and carries skipped rules forward`() {
        val plan = PlanService(TestPlanRepository())
        val zone = plan.createZone(plan.createRoom("Кухня").id, "Плита")
        val ruleRepository = TestRuleRepository()
        val taskRepository = TestTaskRepository()
        val rules = RuleService(ruleRepository, plan)
        val planning = PlanningService(TestGenerationRepository(ruleRepository, taskRepository))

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
        val plan = PlanService(TestPlanRepository())
        val tasks = TaskService(TestTaskRepository(), plan)

        assertEquals("Кухня", plan.createRoom("  Кухня  ").name)
        assertFailsWith<ValidationException> { plan.createRoom("   ") }
        assertFailsWith<NotFoundException> { plan.createZone(999, "Стол") }
        assertFailsWith<NotFoundException> { tasks.create(999, "Протереть", "2026-10-22", 15) }

        val zone = plan.createZone(1, "Стол")
        assertFailsWith<ValidationException> { tasks.create(zone.id, "Протереть", "завтра", 15) }
        assertFailsWith<ValidationException> { tasks.create(zone.id, "Протереть", "2026-10-22", 0) }
    }

    @Test
    fun `task is completed once and remains in its daily plan`() {
        val plan = PlanService(TestPlanRepository())
        val tasks = TaskService(TestTaskRepository(), plan)
        val room = plan.createRoom("Кухня")
        val zone = plan.createZone(room.id, "Стол")
        val task = tasks.create(zone.id, "Протереть стол", "2026-10-22", 15)

        assertEquals(TaskStatus.PLANNED, task.status)
        assertEquals(TaskStatus.DONE, tasks.complete(task.id).status)
        assertFailsWith<ConflictException> { tasks.complete(task.id) }
        assertEquals(TaskStatus.DONE, tasks.listByDate("2026-10-22").single().status)
    }

    @Test
    fun `HTTP gives creation success validation error and duplicate completion conflict`() = testApplication {
        val plan = PlanService(TestPlanRepository())
        val taskRepository = TestTaskRepository()
        val tasks = TaskService(taskRepository, plan)
        val ruleRepository = TestRuleRepository()
        val rules = RuleService(ruleRepository, plan)
        val planning = PlanningService(TestGenerationRepository(ruleRepository, taskRepository))
        application { configureApi(plan, tasks, rules, planning) }

        val room = client.post("/api/rooms") {
            contentType(ContentType.Application.Json)
            setBody("""{"name":"Кухня"}""")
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
            setBody("""{"name":"Стол"}""")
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
            setBody("""{"zoneId":1,"title":"Протереть стол","plannedDate":"2026-10-22","estimatedMinutes":15}""")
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

private class TestPlanRepository : PlanRepository {
    private val rooms = mutableListOf<Room>()
    private val zones = mutableListOf<Zone>()
    override fun listRooms() = rooms.toList()
    override fun findRoom(id: Long) = rooms.find { it.id == id }
    override fun createRoom(name: String) = Room(rooms.size + 1L, name).also(rooms::add)
    override fun listZones(roomId: Long) = zones.filter { it.roomId == roomId }
    override fun findZone(id: Long) = zones.find { it.id == id }
    override fun createZone(roomId: Long, name: String) = Zone(zones.size + 1L, roomId, name).also(zones::add)
}

private class TestTaskRepository : TaskRepository {
    private val tasks = mutableListOf<CleaningTask>()
    fun scheduledMinutes(date: LocalDate): Int = tasks.filter { it.plannedDate == date }.sumOf { it.estimatedMinutes.value }
    override fun createTask(zoneId: Long, title: String, plannedDate: LocalDate, estimatedMinutes: EstimatedMinutes) =
        CleaningTask(tasks.size + 1L, zoneId, title, plannedDate, estimatedMinutes, TaskStatus.PLANNED, null)
            .also(tasks::add)
    override fun listByDate(date: LocalDate) = tasks.filter { it.plannedDate == date }
    override fun findTask(id: Long) = tasks.find { it.id == id }
    override fun markDone(id: Long): CleaningTask? {
        val index = tasks.indexOfFirst { it.id == id && it.status == TaskStatus.PLANNED }
        if (index < 0) return null
        return tasks[index].copy(status = TaskStatus.DONE, completedAt = Instant.parse("2026-10-22T10:00:00Z"))
            .also { tasks[index] = it }
    }
}

private class TestRuleRepository : RuleRepository {
    private val rules = mutableListOf<CleaningRule>()
    override fun create(
        zoneId: Long, title: String, estimatedMinutes: EstimatedMinutes,
        intervalDays: RepeatIntervalDays, priority: CleaningPriority, startDate: LocalDate
    ): CleaningRule = CleaningRule(
        rules.size + 1L, zoneId, title, estimatedMinutes, intervalDays, priority, startDate
    ).also(rules::add)
    override fun list() = rules.toList()
    override fun findRule(id: Long) = rules.find { it.id == id }
    fun advance(id: Long, date: LocalDate) {
        val index = rules.indexOfFirst { it.id == id }
        rules[index] = rules[index].copy(nextDueDate = date.plusDays(rules[index].intervalDays.value.toLong()))
    }
}

private class TestGenerationRepository(
    private val rules: TestRuleRepository,
    private val tasks: TestTaskRepository
) : GenerationRepository {
    override fun <T> inTransaction(date: LocalDate, action: (GenerationSessionRepository) -> T): T = action(object : GenerationSessionRepository {
        override fun scheduledMinutes() = tasks.scheduledMinutes(date)
        override fun dueRules() = rules.list().filter { !it.nextDueDate.isAfter(date) }
        override fun schedule(rule: CleaningRule): CleaningTask {
            val task = tasks.createTask(rule.zoneId, rule.title, date, rule.estimatedMinutes)
            rules.advance(rule.id, date)
            return task
        }
    })
}
