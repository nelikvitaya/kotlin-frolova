package com.frolova.kotlinproject.core.entities

import java.time.Instant
import java.util.UUID

data class CleaningHistory(
    val eventId: UUID,
    val taskId: Long,
    val zoneId: Long,
    val title: String,
    val estimatedMinutes: Int,
    val completedAt: Instant,
)

data class CleaningStatistics(
    val completedTasks: Long,
    val scheduledMinutesCompleted: Long,
)
