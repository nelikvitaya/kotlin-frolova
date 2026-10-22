package com.frolova.kotlinproject.core.entities

import com.frolova.kotlinproject.core.valueobjects.EstimatedMinutes
import com.frolova.kotlinproject.core.valueobjects.statuses.TaskStatus
import java.time.LocalDate
import java.time.Instant

data class CleaningTask
    (
    val id: Long,
    val zoneId: Long,
    val title: String,
    val plannedDate: LocalDate,
    val estimatedMinutes: EstimatedMinutes,
    val status: TaskStatus,
    val completedAt: Instant?
)
