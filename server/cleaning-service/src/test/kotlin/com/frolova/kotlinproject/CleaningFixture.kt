package com.frolova.kotlinproject

import com.frolova.kotlinproject.application.ports.out.GenerationRepository
import com.frolova.kotlinproject.application.ports.out.GenerationSessionRepository
import com.frolova.kotlinproject.application.ports.out.RuleRepository
import com.frolova.kotlinproject.application.ports.out.TaskRepository
import com.frolova.kotlinproject.application.ports.out.ZoneCatalogPort
import com.frolova.kotlinproject.application.services.PlanningService
import com.frolova.kotlinproject.application.services.RuleService
import com.frolova.kotlinproject.application.services.TaskService
import com.frolova.kotlinproject.core.entities.CleaningRule
import com.frolova.kotlinproject.core.entities.CleaningTask
import com.frolova.kotlinproject.core.exceptions.NotFoundException
import com.frolova.kotlinproject.core.valueobjects.CleaningPriority
import com.frolova.kotlinproject.core.valueobjects.EstimatedMinutes
import com.frolova.kotlinproject.core.valueobjects.RepeatIntervalDays
import com.frolova.kotlinproject.core.valueobjects.statuses.TaskStatus
import io.mockk.coEvery
import io.mockk.mockk
import java.time.Instant
import java.time.LocalDate

internal class CleaningFixture {
    val date = "2026-10-22"
    val zones = mockk<ZoneCatalogPort>()
    val taskRepository = TestTaskRepository()
    val ruleRepository = TestRuleRepository()
    val tasks = TaskService(taskRepository, zones)
    val rules = RuleService(ruleRepository, zones)
    val planning = PlanningService(TestGenerationRepository(ruleRepository, taskRepository))

    init {
        coEvery { zones.requireZone(any()) } coAnswers {
            if (firstArg<Long>() != 1L) throw NotFoundException("Zone not found")
        }
    }
}

internal class TestTaskRepository : TaskRepository {
    private val tasks = mutableListOf<CleaningTask>()

    suspend fun scheduledMinutes(date: LocalDate): Int = tasks.filter { it.plannedDate == date }.sumOf { it.estimatedMinutes.value }

    override suspend fun createTask(
        zoneId: Long,
        title: String,
        plannedDate: LocalDate,
        estimatedMinutes: EstimatedMinutes,
    ) = CleaningTask(tasks.size + 1L, zoneId, title, plannedDate, estimatedMinutes, TaskStatus.PLANNED, null)
        .also(tasks::add)

    override suspend fun listByDate(date: LocalDate) = tasks.filter { it.plannedDate == date }

    override suspend fun findTask(id: Long) = tasks.find { it.id == id }

    override suspend fun markDone(id: Long): CleaningTask? {
        val index = tasks.indexOfFirst { it.id == id && it.status == TaskStatus.PLANNED }
        if (index < 0) return null
        return tasks[index]
            .copy(status = TaskStatus.DONE, completedAt = Instant.parse("2026-10-22T10:00:00Z"))
            .also { tasks[index] = it }
    }
}

internal class TestRuleRepository : RuleRepository {
    private val rules = mutableListOf<CleaningRule>()

    override suspend fun create(
        zoneId: Long,
        title: String,
        estimatedMinutes: EstimatedMinutes,
        intervalDays: RepeatIntervalDays,
        priority: CleaningPriority,
        startDate: LocalDate,
    ): CleaningRule =
        CleaningRule(
            rules.size + 1L,
            zoneId,
            title,
            estimatedMinutes,
            intervalDays,
            priority,
            startDate,
        ).also(rules::add)

    override suspend fun list() = rules.toList()

    override suspend fun findRule(id: Long) = rules.find { it.id == id }

    suspend fun advance(
        id: Long,
        date: LocalDate,
    ) {
        val index = rules.indexOfFirst { it.id == id }
        rules[index] = rules[index].copy(nextDueDate = date.plusDays(rules[index].intervalDays.value.toLong()))
    }
}

internal class TestGenerationRepository(
    private val rules: TestRuleRepository,
    private val tasks: TestTaskRepository,
) : GenerationRepository {
    override suspend fun <T> inTransaction(
        date: LocalDate,
        action: suspend (GenerationSessionRepository) -> T,
    ): T =
        action(
            object : GenerationSessionRepository {
                override suspend fun scheduledMinutes() = tasks.scheduledMinutes(date)

                override suspend fun dueRules() = rules.list().filter { !it.nextDueDate.isAfter(date) }

                override suspend fun schedule(rule: CleaningRule): CleaningTask {
                    val task = tasks.createTask(rule.zoneId, rule.title, date, rule.estimatedMinutes)
                    rules.advance(rule.id, date)
                    return task
                }
            },
        )
}
