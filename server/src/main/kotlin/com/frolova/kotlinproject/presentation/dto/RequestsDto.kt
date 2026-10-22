package com.frolova.kotlinproject.presentation.dto

import kotlinx.serialization.Serializable

@Serializable data class NameRequest(val name: String)

@Serializable data class CreateTaskRequest(
    val zoneId: Long,
    val title: String,
    val plannedDate: String,
    val estimatedMinutes: Int
)

@Serializable data class CreateRuleRequest(
    val zoneId: Long,
    val title: String,
    val estimatedMinutes: Int,
    val intervalDays: Int,
    val priority: Int,
    val startDate: String
)

@Serializable data class GeneratePlanRequest(val date: String, val budgetMinutes: Int)
