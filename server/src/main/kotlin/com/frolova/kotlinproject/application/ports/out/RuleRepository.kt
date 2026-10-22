package com.frolova.kotlinproject.application.ports.out

import com.frolova.kotlinproject.core.entities.CleaningRule
import com.frolova.kotlinproject.core.valueobjects.CleaningPriority
import com.frolova.kotlinproject.core.valueobjects.EstimatedMinutes
import com.frolova.kotlinproject.core.valueobjects.RepeatIntervalDays
import java.time.LocalDate

interface RuleRepository {
    fun create(
        zoneId: Long,
        title: String,
        estimatedMinutes: EstimatedMinutes,
        intervalDays: RepeatIntervalDays,
        priority: CleaningPriority,
        startDate: LocalDate
    ) : CleaningRule

    fun list(): List<CleaningRule>

    fun findRule(id: Long): CleaningRule?
}