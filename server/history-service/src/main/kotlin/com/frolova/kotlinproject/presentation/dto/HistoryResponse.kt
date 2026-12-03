package com.frolova.kotlinproject.presentation.dto

import kotlinx.serialization.Serializable

@Serializable
data class HistoryResponse(
    val eventId: String,
    val taskId: Long,
    val zoneId: Long,
    val title: String,
    val estimatedMinutes: Int,
    val completedAt: String,
)

@Serializable
data class StatisticsResponse(
    val completedTasks: Long,
    val scheduledMinutesCompleted: Long,
)
