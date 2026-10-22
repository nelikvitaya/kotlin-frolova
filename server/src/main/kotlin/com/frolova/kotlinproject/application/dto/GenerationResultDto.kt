package com.frolova.kotlinproject.application.dto

import com.frolova.kotlinproject.core.entities.CleaningRule
import com.frolova.kotlinproject.core.entities.CleaningTask
import java.time.LocalDate

data class GenerationResultDto
    (
    val date: LocalDate,
    val budgetMinutes: Int,
    val scheduledMinutes: Int,
    val createdTasks: List<CleaningTask>,
    val skippedRules: List<CleaningRule>
)
