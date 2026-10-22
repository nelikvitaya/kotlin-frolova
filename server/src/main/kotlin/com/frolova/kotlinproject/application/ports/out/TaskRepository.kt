package com.frolova.kotlinproject.application.ports.out

import com.frolova.kotlinproject.core.entities.CleaningTask
import com.frolova.kotlinproject.core.valueobjects.EstimatedMinutes
import java.time.LocalDate

interface TaskRepository {
    fun createTask(
        zoneId: Long,
        title: String,
        plannedDate: LocalDate,
        estimatedMinutes: EstimatedMinutes
    ) : CleaningTask

    fun listByDate(date: LocalDate): List<CleaningTask>

    fun findTask(id: Long): CleaningTask?

    fun markDone(id: Long): CleaningTask?
}