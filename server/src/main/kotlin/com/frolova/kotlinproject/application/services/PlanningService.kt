package com.frolova.kotlinproject.application.services

import com.frolova.kotlinproject.application.dto.GenerationResultDto
import com.frolova.kotlinproject.application.ports.out.GenerationRepository
import com.frolova.kotlinproject.application.services.utils.parseDate
import com.frolova.kotlinproject.core.entities.CleaningRule
import com.frolova.kotlinproject.core.entities.CleaningTask
import com.frolova.kotlinproject.core.exceptions.ValidationException

class PlanningService(private val repository: GenerationRepository)
{
    fun generate(date: String, budgetMinutes: Int) : GenerationResultDto
    {
        val plannedDate = parseDate(date)

        if (budgetMinutes !in 1..1440)
        {
            throw ValidationException("limit of time must be between 1 and 1440")
        }

        return repository.inTransaction(plannedDate)
        {
            session ->

            var usedMinutes = session.scheduledMinutes()

            val createdTasks = mutableListOf<CleaningTask>()
            val skippedRules = mutableListOf<CleaningRule>()

            val dueRules = session.dueRules().sortedWith(
                compareByDescending<CleaningRule>
                {
                    rule -> rule.priority.value
                }
                    .thenBy
                    {
                        rule -> rule.nextDueDate
                    }
                    .thenBy
                    {
                        rule -> rule.id
                    }
            )

            for (rule in dueRules)
            {
                val ruleMinutes = rule.estimatedMinutes.value
                val freeMinutes = budgetMinutes - usedMinutes

                if (ruleMinutes <= freeMinutes)
                {
                    val task = session.schedule(rule)

                    createdTasks.add(task)

                    usedMinutes += ruleMinutes
                }
                else
                {
                    skippedRules.add(rule)
                }
            }

            GenerationResultDto(
                date = plannedDate,
                budgetMinutes = budgetMinutes,
                scheduledMinutes = usedMinutes,
                createdTasks = createdTasks,
                skippedRules = skippedRules
            )
        }
    }
}