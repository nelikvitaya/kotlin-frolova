package com.frolova.kotlinproject.infrastructure.persistence

import com.frolova.kotlinproject.application.ports.out.RuleRepository
import com.frolova.kotlinproject.core.entities.CleaningRule
import com.frolova.kotlinproject.core.valueobjects.CleaningPriority
import com.frolova.kotlinproject.core.valueobjects.EstimatedMinutes
import com.frolova.kotlinproject.core.valueobjects.RepeatIntervalDays
import com.frolova.kotlinproject.infrastructure.persistence.entities.CleaningRuleJpa
import com.frolova.kotlinproject.infrastructure.persistence.mappers.toDomain
import jakarta.persistence.EntityManagerFactory
import java.time.LocalDate

class JpaRuleRepository(private val factory: EntityManagerFactory) : RuleRepository
{
    override fun create(
        zoneId: Long,
        title: String,
        estimatedMinutes: EstimatedMinutes,
        intervalDays: RepeatIntervalDays,
        priority: CleaningPriority,
        startDate: LocalDate
    ): CleaningRule
    {
        return withTransaction(factory)
        {
            manager ->
            val ruleJpa = CleaningRuleJpa(
                zoneId = zoneId,
                title = title,
                estimatedMinutes = estimatedMinutes.value,
                intervalDays = intervalDays.value,
                priority = priority.value,
                nextDueDate = startDate
            )

            manager.persist(ruleJpa)
            manager.flush()

            val rule: CleaningRule = ruleJpa.toDomain()

            rule
        }
    }

    override fun list(): List<CleaningRule>
    {
        return withEntityManager(factory)
        {
            manager ->
            val query = manager.createQuery(
                "select r from CleaningRuleJpa r order by r.id",
                CleaningRuleJpa::class.java
            )

            val jpaRules: List<CleaningRuleJpa> = query.resultList
            val rules = mutableListOf<CleaningRule>()

            for (jpaRule in jpaRules)
            {
                val rule: CleaningRule = jpaRule.toDomain()
                rules.add(rule)
            }

            rules
        }
    }

    override fun findRule(id: Long): CleaningRule?
    {
        return withEntityManager(factory)
        {
            manager ->
            val ruleJpa: CleaningRuleJpa? = manager.find(CleaningRuleJpa::class.java, id)

            if (ruleJpa == null)
            {
                null
            }
            else
            {
                ruleJpa.toDomain()
            }
        }
    }
}