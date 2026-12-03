package com.frolova.kotlinproject.infrastructure.persistence.adapters

import com.frolova.kotlinproject.application.ports.out.RuleRepository
import com.frolova.kotlinproject.core.entities.CleaningRule
import com.frolova.kotlinproject.core.valueobjects.CleaningPriority
import com.frolova.kotlinproject.core.valueobjects.EstimatedMinutes
import com.frolova.kotlinproject.core.valueobjects.RepeatIntervalDays
import com.frolova.kotlinproject.infrastructure.persistence.Database
import com.frolova.kotlinproject.infrastructure.persistence.mappers.toRule
import com.frolova.kotlinproject.infrastructure.persistence.query
import java.time.LocalDate

class R2dbcRuleRepository(
    private val database: Database,
) : RuleRepository {
    override suspend fun create(
        zoneId: Long,
        title: String,
        estimatedMinutes: EstimatedMinutes,
        intervalDays: RepeatIntervalDays,
        priority: CleaningPriority,
        startDate: LocalDate,
    ): CleaningRule =
        database.transaction {
            it
                .query(
                    """
                    INSERT INTO cleaning_rules(zone_id, title, estimated_minutes, interval_days, priority, next_due_date)
                    VALUES ($1, $2, $3, $4, $5, $6) RETURNING *
                    """.trimIndent(),
                    listOf(zoneId, title, estimatedMinutes.value, intervalDays.value, priority.value, startDate),
                ) { row -> row.toRule() }
                .single()
        }

    override suspend fun list(): List<CleaningRule> = database.read { it.query("SELECT * FROM cleaning_rules ORDER BY id") { row -> row.toRule() } }

    override suspend fun findRule(id: Long): CleaningRule? = database.read { it.query("SELECT * FROM cleaning_rules WHERE id = $1", listOf(id)) { row -> row.toRule() }.singleOrNull() }
}
