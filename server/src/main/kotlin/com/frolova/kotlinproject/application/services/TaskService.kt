package com.frolova.kotlinproject.application.services

import com.frolova.kotlinproject.application.ports.out.TaskRepository
import com.frolova.kotlinproject.application.services.utils.normalizedName
import com.frolova.kotlinproject.application.services.utils.parseDate
import com.frolova.kotlinproject.application.services.utils.positiveId
import com.frolova.kotlinproject.core.entities.CleaningTask
import com.frolova.kotlinproject.core.exceptions.ConflictException
import com.frolova.kotlinproject.core.exceptions.NotFoundException
import com.frolova.kotlinproject.core.valueobjects.EstimatedMinutes

class TaskService(private val repository: TaskRepository, private val planService: PlanService) {
    fun create(
        zoneId: Long,
        title: String,
        plannedDate: String,
        estimatedMinutes: Int
    ): CleaningTask
    {
        planService.requireZone(zoneId)

        val cleanTitle = normalizedName(title, "task's name", 120)

        val date = parseDate(plannedDate)

        val duration = EstimatedMinutes.of(estimatedMinutes)

        return repository.createTask(zoneId, cleanTitle, date, duration)
    }

    fun listByDate(date: String): List<CleaningTask>
    {
        val parsedDate = parseDate(date)

        return repository.listByDate(parsedDate)
    }

    fun get(id: Long): CleaningTask
    {
        positiveId(id, "taskId")

        val task: CleaningTask? = repository.findTask(id)

        if (task == null)
        {
            throw NotFoundException("task $id not found")
        }

        return task
    }

    fun complete(id: Long): CleaningTask
    {
        positiveId(id, "taskId")

        val completedTask: CleaningTask? = repository.markDone(id)

        if (completedTask != null)
        {
            return completedTask
        }

        get(id)

        throw ConflictException("task $id is already done")
    }

}