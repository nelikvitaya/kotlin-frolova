package com.frolova.kotlinproject.application.ports.out

import com.frolova.kotlinproject.core.entities.CleaningRule
import com.frolova.kotlinproject.core.entities.CleaningTask

interface GenerationSessionRepository {
    suspend fun scheduledMinutes(): Int

    suspend fun dueRules(): List<CleaningRule>

    suspend fun schedule(rule: CleaningRule): CleaningTask
}
