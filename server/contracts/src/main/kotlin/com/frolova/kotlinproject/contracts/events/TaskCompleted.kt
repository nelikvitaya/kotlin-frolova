package com.frolova.kotlinproject.contracts.events

import kotlinx.serialization.Serializable

@Serializable
data class TaskCompleted(
    val eventId: String,
    val taskId: Long,
    val zoneId: Long,
    val title: String,
    val estimatedMinutes: Int,
    val completedAt: String,
    val version: Int = 1,
)
