package com.frolova.kotlinproject.infrastructure.persistence.adapters

import com.frolova.kotlinproject.application.ports.out.GenerationRepository
import com.frolova.kotlinproject.application.ports.out.GenerationSessionRepository
import com.frolova.kotlinproject.core.entities.CleaningRule
import com.frolova.kotlinproject.core.entities.CleaningTask
import com.frolova.kotlinproject.infrastructure.persistence.Database
import com.frolova.kotlinproject.infrastructure.persistence.execute
import com.frolova.kotlinproject.infrastructure.persistence.long
import com.frolova.kotlinproject.infrastructure.persistence.mappers.toRule
import com.frolova.kotlinproject.infrastructure.persistence.mappers.toTask
import com.frolova.kotlinproject.infrastructure.persistence.query
import io.r2dbc.spi.Connection
import java.time.LocalDate

class R2dbcGenerationRepository(
    private val database: Database,
) : GenerationRepository {
    override suspend fun <T> inTransaction(
        date: LocalDate,
        action: suspend (GenerationSessionRepository) -> T,
    ): T =
        database.transaction { connection ->
            connection.query("SELECT pg_advisory_xact_lock(723091)") { 1 }
            action(Session(connection, date))
        }

    private class Session(
        private val connection: Connection,
        private val date: LocalDate,
    ) : GenerationSessionRepository {
        private val lockedRules = mutableMapOf<Long, CleaningRule>()

        override suspend fun scheduledMinutes(): Int =
            connection
                .query(
                    "SELECT COALESCE(SUM(estimated_minutes), 0) AS total FROM cleaning_tasks WHERE planned_date = $1",
                    listOf(date),
                ) { it.long("total") }
                .single()
                .toInt()

        override suspend fun dueRules(): List<CleaningRule> {
            val rules =
                connection.query(
                    """
                    SELECT * FROM cleaning_rules WHERE next_due_date <= $1
                    ORDER BY priority DESC, next_due_date, id FOR UPDATE
                    """.trimIndent(),
                    listOf(date),
                ) { it.toRule() }
            rules.forEach { lockedRules[it.id] = it }
            return rules
        }

        override suspend fun schedule(rule: CleaningRule): CleaningTask {
            check(lockedRules.remove(rule.id) == rule) { "Rule is not locked for this generation" }
            val task =
                connection
                    .query(
                        """
                        INSERT INTO cleaning_tasks(zone_id, title, planned_date, estimated_minutes, rule_id)
                        VALUES ($1, $2, $3, $4, $5) RETURNING *
                        """.trimIndent(),
                        listOf(rule.zoneId, rule.title, date, rule.estimatedMinutes.value, rule.id),
                    ) { it.toTask() }
                    .single()
            connection.execute(
                "UPDATE cleaning_rules SET next_due_date = $1 WHERE id = $2",
                listOf(date.plusDays(rule.intervalDays.value.toLong()), rule.id),
            )
            return task
        }
    }
}
