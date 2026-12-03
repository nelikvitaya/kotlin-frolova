package com.frolova.kotlinproject.application.ports.out

import com.frolova.kotlinproject.core.entities.CleaningRule
import com.frolova.kotlinproject.core.valueobjects.CleaningPriority
import com.frolova.kotlinproject.core.valueobjects.EstimatedMinutes
import com.frolova.kotlinproject.core.valueobjects.RepeatIntervalDays
import java.time.LocalDate

interface RuleRepository {
    suspend fun create(
        zoneId: Long,
        title: String,
        estimatedMinutes: EstimatedMinutes,
        intervalDays: RepeatIntervalDays,
        priority: CleaningPriority,
        startDate: LocalDate,
    ): CleaningRule

    suspend fun list(): List<CleaningRule>

    suspend fun findRule(id: Long): CleaningRule?
}
