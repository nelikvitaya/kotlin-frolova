package com.frolova.kotlinproject.application.services

import com.frolova.kotlinproject.application.ports.out.RuleRepository
import com.frolova.kotlinproject.application.ports.out.ZoneCatalogPort
import com.frolova.kotlinproject.application.services.utils.normalizedName
import com.frolova.kotlinproject.application.services.utils.parseDate
import com.frolova.kotlinproject.application.services.utils.positiveId
import com.frolova.kotlinproject.core.entities.CleaningRule
import com.frolova.kotlinproject.core.exceptions.NotFoundException
import com.frolova.kotlinproject.core.valueobjects.CleaningPriority
import com.frolova.kotlinproject.core.valueobjects.EstimatedMinutes
import com.frolova.kotlinproject.core.valueobjects.RepeatIntervalDays

class RuleService(
    private val repository: RuleRepository,
    private val zoneCatalog: ZoneCatalogPort,
) {
    suspend fun create(
        zoneId: Long,
        title: String,
        estimatedMinutes: Int,
        intervalDays: Int,
        priority: Int,
        startDate: String,
    ): CleaningRule {
        val cleanTitle = normalizedName(title, "rule's name", 120)
        val duration = EstimatedMinutes.of(estimatedMinutes)
        val interval = RepeatIntervalDays.of(intervalDays)
        val cleaningPriority = CleaningPriority.of(priority)
        val date = parseDate(startDate)
        zoneCatalog.requireZone(positiveId(zoneId, "zoneId"))

        return repository.create(
            zoneId = zoneId,
            title = cleanTitle,
            estimatedMinutes = duration,
            intervalDays = interval,
            priority = cleaningPriority,
            startDate = date,
        )
    }

    suspend fun list(): List<CleaningRule> = repository.list()

    suspend fun get(id: Long): CleaningRule {
        positiveId(id, "ruleId")

        val rule: CleaningRule? = repository.findRule(id)

        if (rule == null) {
            throw NotFoundException("rule $id not found")
        }

        return rule
    }
}
