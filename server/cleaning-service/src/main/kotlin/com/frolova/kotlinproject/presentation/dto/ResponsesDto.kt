package com.frolova.kotlinproject.presentation.dto

import kotlinx.serialization.Serializable

@Serializable data class TaskResponse(
    val id: Long,
    val zoneId: Long,
    val title: String,
    val plannedDate: String,
    val estimatedMinutes: Int,
    val status: String,
    val completedAt: String?,
)

@Serializable data class RuleResponse(
    val id: Long,
    val zoneId: Long,
    val title: String,
    val estimatedMinutes: Int,
    val intervalDays: Int,
    val priority: Int,
    val nextDueDate: String,
)

@Serializable data class GenerationResponse(
    val date: String,
    val budgetMinutes: Int,
    val scheduledMinutes: Int,
    val createdTasks: List<TaskResponse>,
    val skippedRules: List<RuleResponse>,
)
