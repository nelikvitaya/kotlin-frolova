package com.frolova.kotlinproject.infrastructure.persistence.adapters

import com.frolova.kotlinproject.application.ports.out.HistoryRepository
import com.frolova.kotlinproject.core.entities.CleaningHistory
import com.frolova.kotlinproject.core.entities.CleaningStatistics
import com.frolova.kotlinproject.infrastructure.persistence.Database
import com.frolova.kotlinproject.infrastructure.persistence.execute
import com.frolova.kotlinproject.infrastructure.persistence.long
import com.frolova.kotlinproject.infrastructure.persistence.mappers.toHistory
import com.frolova.kotlinproject.infrastructure.persistence.query
import java.time.Instant
import java.time.ZoneOffset

class R2dbcHistoryRepository(
    private val database: Database,
) : HistoryRepository {
    override suspend fun append(entry: CleaningHistory) {
        database.transaction {
            it.execute(
                """
                INSERT INTO cleaning_history(event_id, task_id, zone_id, title, estimated_minutes, completed_at)
                VALUES ($1, $2, $3, $4, $5, $6) ON CONFLICT DO NOTHING
                """.trimIndent(),
                listOf(
                    entry.eventId,
                    entry.taskId,
                    entry.zoneId,
                    entry.title,
                    entry.estimatedMinutes,
                    entry.completedAt.atOffset(ZoneOffset.UTC),
                ),
            )
        }
    }

    override suspend fun list(
        from: Instant,
        until: Instant,
        limit: Int,
        offset: Int,
    ): List<CleaningHistory> =
        database.read {
            it.query(
                """
                SELECT * FROM cleaning_history WHERE completed_at >= $1 AND completed_at < $2
                ORDER BY completed_at DESC, task_id DESC LIMIT $3 OFFSET $4
                """.trimIndent(),
                listOf(from.atOffset(ZoneOffset.UTC), until.atOffset(ZoneOffset.UTC), limit, offset),
            ) { row -> row.toHistory() }
        }

    override suspend fun statistics(
        from: Instant,
        until: Instant,
    ): CleaningStatistics =
        database.read {
            it
                .query(
                    """
                    SELECT COUNT(*) AS count, COALESCE(SUM(estimated_minutes), 0) AS minutes FROM cleaning_history
                    WHERE completed_at >= $1 AND completed_at < $2
                    """.trimIndent(),
                    listOf(from.atOffset(ZoneOffset.UTC), until.atOffset(ZoneOffset.UTC)),
                ) { row ->
                    CleaningStatistics(row.long("count"), row.long("minutes"))
                }.single()
        }
}
