package com.frolova.kotlinproject

import com.frolova.kotlinproject.application.ports.out.GenerationRepository
import com.frolova.kotlinproject.application.ports.out.GenerationSessionRepository
import com.frolova.kotlinproject.application.ports.out.PlanRepository
import com.frolova.kotlinproject.application.ports.out.RuleRepository
import com.frolova.kotlinproject.application.ports.out.TaskRepository
import com.frolova.kotlinproject.application.services.PlanService
import com.frolova.kotlinproject.application.services.PlanningService
import com.frolova.kotlinproject.application.services.RuleService
import com.frolova.kotlinproject.application.services.TaskService
import com.frolova.kotlinproject.core.entities.CleaningRule
import com.frolova.kotlinproject.core.entities.CleaningTask
import com.frolova.kotlinproject.core.entities.Room
import com.frolova.kotlinproject.core.entities.Zone
import com.frolova.kotlinproject.core.valueobjects.CleaningPriority
import com.frolova.kotlinproject.core.valueobjects.EstimatedMinutes
import com.frolova.kotlinproject.core.valueobjects.RepeatIntervalDays
import com.frolova.kotlinproject.core.valueobjects.statuses.TaskStatus
import io.mockk.every
import io.mockk.mockk
import java.time.Instant
import java.time.LocalDate

internal class ServerLabFixture(
    val roomName: String = "Кухня",
    val zoneName: String = "Стол",
    val taskTitle: String = "Протереть стол",
    val date: String = "2026-10-22"
) {
    private val rooms = mutableListOf<Room>()
    private val zones = mutableListOf<Zone>()
    val planRepository = mockk<PlanRepository>()
    val taskRepository = TestTaskRepository()
    val ruleRepository = TestRuleRepository()
    val plan = PlanService(planRepository)
    val tasks = TaskService(taskRepository, plan)
    val rules = RuleService(ruleRepository, plan)
    val planning = PlanningService(TestGenerationRepository(ruleRepository, taskRepository))

    init {
        every { planRepository.listRooms() } answers { rooms.toList() }
        every { planRepository.findRoom(any()) } answers {
            rooms.find { it.id == firstArg<Long>() }
        }
        every { planRepository.createRoom(any()) } answers {
            Room(rooms.size + 1L, firstArg()).also(rooms::add)
        }
        every { planRepository.listZones(any()) } answers {
            zones.filter { it.roomId == firstArg<Long>() }
        }
        every { planRepository.findZone(any()) } answers {
            zones.find { it.id == firstArg<Long>() }
        }
        every { planRepository.createZone(any(), any()) } answers {
            Zone(zones.size + 1L, firstArg(), secondArg()).also(zones::add)
        }
    }
}

internal class TestTaskRepository : TaskRepository
{
    private val tasks = mutableListOf<CleaningTask>()
    fun scheduledMinutes(date: LocalDate): Int =
        tasks.filter { it.plannedDate == date }.sumOf { it.estimatedMinutes.value }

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

internal class TestRuleRepository : RuleRepository
{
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

internal class TestGenerationRepository(
    private val rules: TestRuleRepository,
    private val tasks: TestTaskRepository
) : GenerationRepository
{
    override fun <T> inTransaction(date: LocalDate, action: (GenerationSessionRepository) -> T): T =
        action(object : GenerationSessionRepository {
            override fun scheduledMinutes() = tasks.scheduledMinutes(date)
            override fun dueRules() = rules.list().filter { !it.nextDueDate.isAfter(date) }
            override fun schedule(rule: CleaningRule): CleaningTask {
                val task = tasks.createTask(rule.zoneId, rule.title, date, rule.estimatedMinutes)
                rules.advance(rule.id, date)
                return task
            }
        })
}
