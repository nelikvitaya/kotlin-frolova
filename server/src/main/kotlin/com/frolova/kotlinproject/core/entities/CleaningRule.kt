package com.frolova.kotlinproject.core.entities

import com.frolova.kotlinproject.core.valueobjects.CleaningPriority
import com.frolova.kotlinproject.core.valueobjects.EstimatedMinutes
import com.frolova.kotlinproject.core.valueobjects.RepeatIntervalDays
import java.time.LocalDate

data class CleaningRule
    (
    val id: Long,
    val zoneId: Long,
    val title: String,
    val estimatedMinutes: EstimatedMinutes,
    val intervalDays: RepeatIntervalDays,
    val priority: CleaningPriority,
    val nextDueDate: LocalDate
)
