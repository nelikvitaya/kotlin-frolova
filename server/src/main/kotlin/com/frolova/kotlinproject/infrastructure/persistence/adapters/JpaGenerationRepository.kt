package com.frolova.kotlinproject.infrastructure.persistence

import com.frolova.kotlinproject.application.ports.out.GenerationRepository
import com.frolova.kotlinproject.application.ports.out.GenerationSessionRepository
import com.frolova.kotlinproject.core.entities.CleaningRule
import com.frolova.kotlinproject.core.entities.CleaningTask
import com.frolova.kotlinproject.infrastructure.persistence.entities.CleaningRuleJpa
import com.frolova.kotlinproject.infrastructure.persistence.entities.CleaningTaskJpa
import com.frolova.kotlinproject.infrastructure.persistence.mappers.toDomain
import jakarta.persistence.EntityManager
import jakarta.persistence.EntityManagerFactory
import jakarta.persistence.LockModeType
import java.time.LocalDate

class JpaGenerationRepository(private val factory: EntityManagerFactory) : GenerationRepository
{
    override fun <T> inTransaction(
        date: LocalDate,
        action: (GenerationSessionRepository) -> T
    ): T
    {
        return withTransaction(factory)
        {
            manager ->
            val session = JpaSession(manager, date)

            action(session)
        }
    }

    private class JpaSession(
        private val manager: EntityManager,
        private val date: LocalDate
    ) : GenerationSessionRepository
    {
        private val dueEntities: List<CleaningRuleJpa> = loadDueEntities()

        private fun loadDueEntities(): List<CleaningRuleJpa>
        {
            val query = manager.createQuery(
                """
                select r
                from CleaningRuleJpa r
                where r.nextDueDate <= :date
                order by r.priority desc, r.nextDueDate, r.id
                """.trimIndent(),
                CleaningRuleJpa::class.java
            )

            query.setParameter("date", date)
            query.setLockMode(LockModeType.PESSIMISTIC_WRITE)

            return query.resultList
        }

        override fun scheduledMinutes(): Int
        {
            val query = manager.createQuery(
                """
                select coalesce(sum(t.estimatedMinutes), 0)
                from CleaningTaskJpa t
                where t.plannedDate = :date
                """.trimIndent(),
                Long::class.javaObjectType
            )

            query.setParameter("date", date)

            val total: Long = query.singleResult

            return total.toInt()
        }

        override fun dueRules(): List<CleaningRule>
        {
            val rules = mutableListOf<CleaningRule>()

            for (entity in dueEntities)
            {
                val rule = entity.toDomain()
                rules.add(rule)
            }

            return rules
        }

        override fun schedule(rule: CleaningRule): CleaningTask
        {
            val entity: CleaningRuleJpa? = dueEntities.firstOrNull { candidate ->
                candidate.id == rule.id
            }

            if (entity == null)
            {
                error("rule ${rule.id} is not locked for this generation")
            }

            val task = CleaningTaskJpa(
                zoneId = rule.zoneId,
                title = rule.title,
                plannedDate = date,
                estimatedMinutes = rule.estimatedMinutes.value,
                ruleId = rule.id
            )

            manager.persist(task)

            val nextDate = date.plusDays(rule.intervalDays.value.toLong())
            entity.nextDueDate = nextDate

            manager.flush()

            val domainTask = task.toDomain()
            return domainTask
        }
    }
}