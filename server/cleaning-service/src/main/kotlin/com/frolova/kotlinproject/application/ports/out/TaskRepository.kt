package com.frolova.kotlinproject.application.ports.out

import com.frolova.kotlinproject.core.entities.CleaningTask
import com.frolova.kotlinproject.core.valueobjects.EstimatedMinutes
import java.time.LocalDate

interface TaskRepository {
    suspend fun createTask(
        zoneId: Long,
        title: String,
        plannedDate: LocalDate,
        estimatedMinutes: EstimatedMinutes,
    ): CleaningTask

    suspend fun listByDate(date: LocalDate): List<CleaningTask>

    suspend fun findTask(id: Long): CleaningTask?

    suspend fun markDone(id: Long): CleaningTask?
}
