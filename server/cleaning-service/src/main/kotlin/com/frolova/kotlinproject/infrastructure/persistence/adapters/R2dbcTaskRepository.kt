package com.frolova.kotlinproject.infrastructure.persistence.adapters

import com.frolova.kotlinproject.application.ports.out.TaskRepository
import com.frolova.kotlinproject.contracts.events.TaskCompleted
import com.frolova.kotlinproject.core.entities.CleaningTask
import com.frolova.kotlinproject.core.valueobjects.EstimatedMinutes
import com.frolova.kotlinproject.infrastructure.persistence.Database
import com.frolova.kotlinproject.infrastructure.persistence.execute
import com.frolova.kotlinproject.infrastructure.persistence.mappers.toTask
import com.frolova.kotlinproject.infrastructure.persistence.query
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.util.UUID

class R2dbcTaskRepository(
    private val database: Database,
) : TaskRepository {
    override suspend fun createTask(
        zoneId: Long,
        title: String,
        plannedDate: LocalDate,
        estimatedMinutes: EstimatedMinutes,
    ): CleaningTask =
        database.transaction {
            it.query("SELECT pg_advisory_xact_lock(723091)") { 1 }
            it
                .query(
                    """
                    INSERT INTO cleaning_tasks(zone_id, title, planned_date, estimated_minutes)
                    VALUES ($1, $2, $3, $4) RETURNING *
                    """.trimIndent(),
                    listOf(zoneId, title, plannedDate, estimatedMinutes.value),
                ) { row -> row.toTask() }
                .single()
        }

    override suspend fun listByDate(date: LocalDate): List<CleaningTask> = database.read { it.query("SELECT * FROM cleaning_tasks WHERE planned_date = $1 ORDER BY id", listOf(date)) { row -> row.toTask() } }

    override suspend fun findTask(id: Long): CleaningTask? = database.read { it.query("SELECT * FROM cleaning_tasks WHERE id = $1", listOf(id)) { row -> row.toTask() }.singleOrNull() }

    override suspend fun markDone(id: Long): CleaningTask? =
        database.transaction { connection ->
            val task =
                connection
                    .query(
                        """
                        UPDATE cleaning_tasks SET status = 'DONE', completed_at = CURRENT_TIMESTAMP
                        WHERE id = $1 AND status = 'PLANNED' RETURNING *
                        """.trimIndent(),
                        listOf(id),
                    ) { row -> row.toTask() }
                    .singleOrNull()
            if (task != null) {
                val eventId = UUID.randomUUID()
                val event =
                    TaskCompleted(
                        eventId.toString(),
                        task.id,
                        task.zoneId,
                        task.title,
                        task.estimatedMinutes.value,
                        checkNotNull(task.completedAt).toString(),
                    )
                connection.execute(
                    "INSERT INTO outbox(event_id, task_id, payload) VALUES ($1, $2, $3)",
                    listOf(eventId, task.id, Json.encodeToString(event)),
                )
            }
            task
        }
}
