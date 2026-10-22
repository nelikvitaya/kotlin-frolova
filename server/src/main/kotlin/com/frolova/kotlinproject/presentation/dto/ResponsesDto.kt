package com.frolova.kotlinproject.presentation.dto

import kotlinx.serialization.Serializable

@Serializable data class RoomResponse(val id: Long, val name: String)
@Serializable data class ZoneResponse(val id: Long, val roomId: Long, val name: String)
@Serializable data class TaskResponse(
    val id: Long,
    val zoneId: Long,
    val title: String,
    val plannedDate: String,
    val estimatedMinutes: Int,
    val status: String,
    val completedAt: String?
)
@Serializable data class ErrorResponse(val code: String, val message: String)
@Serializable data class HealthResponse(val status: String)

@Serializable data class RuleResponse(
    val id: Long,
    val zoneId: Long,
    val title: String,
    val estimatedMinutes: Int,
    val intervalDays: Int,
    val priority: Int,
    val nextDueDate: String
)

@Serializable data class GenerationResponse(
    val date: String,
    val budgetMinutes: Int,
    val scheduledMinutes: Int,
    val createdTasks: List<TaskResponse>,
    val skippedRules: List<RuleResponse>
)
