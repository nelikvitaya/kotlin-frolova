package com.frolova.kotlinproject.application.ports.out

import com.frolova.kotlinproject.core.entities.CleaningRule
import com.frolova.kotlinproject.core.entities.CleaningTask

interface GenerationSessionRepository
{
    fun scheduledMinutes() : Int

    fun dueRules() : List<CleaningRule>

    fun schedule(rule: CleaningRule) : CleaningTask
}