package com.frolova.kotlinproject.application.services

import com.frolova.kotlinproject.application.ports.out.RuleRepository
import com.frolova.kotlinproject.application.services.utils.normalizedName
import com.frolova.kotlinproject.application.services.utils.parseDate
import com.frolova.kotlinproject.application.services.utils.positiveId
import com.frolova.kotlinproject.core.entities.CleaningRule
import com.frolova.kotlinproject.core.valueobjects.CleaningPriority
import com.frolova.kotlinproject.core.valueobjects.EstimatedMinutes
import com.frolova.kotlinproject.core.valueobjects.RepeatIntervalDays
import io.ktor.server.plugins.NotFoundException

class RuleService(private val repository: RuleRepository, private val planService: PlanService)
{
    fun create(
        zoneId: Long,
        title: String,
        estimatedMinutes: Int,
        intervalDays: Int,
        priority: Int,
        startDate: String
    ): CleaningRule
    {
        planService.requireZone(zoneId)

        return repository.create(
            zoneId = zoneId,
            title = normalizedName(title, "rule's name", 120),
            estimatedMinutes = EstimatedMinutes.of(estimatedMinutes),
            intervalDays = RepeatIntervalDays.of(intervalDays),
            priority = CleaningPriority.of(priority),
            startDate = parseDate(startDate)
        )
    }

    fun list(): List<CleaningRule>
    {
        return repository.list()
    }

    fun get(id: Long): CleaningRule
    {
        positiveId(id, "ruleId")

        val rule: CleaningRule? = repository.findRule(id)

        if (rule == null)
        {
            throw NotFoundException("rule $id not found")
        }

        return rule
    }
}