package com.frolova.kotlinproject.infrastructure.persistence

import com.frolova.kotlinproject.application.ports.out.TaskRepository
import com.frolova.kotlinproject.core.entities.CleaningTask
import com.frolova.kotlinproject.core.valueobjects.EstimatedMinutes
import com.frolova.kotlinproject.infrastructure.persistence.entities.CleaningTaskJpa
import com.frolova.kotlinproject.infrastructure.persistence.mappers.toDomain
import jakarta.persistence.EntityManagerFactory
import java.time.Instant
import java.time.LocalDate

class JpaTaskRepository(private val factory: EntityManagerFactory) : TaskRepository
{
    override fun createTask(
        zoneId: Long,
        title: String,
        plannedDate: LocalDate,
        estimatedMinutes: EstimatedMinutes
    ): CleaningTask
    {
        return withTransaction(factory)
        {
            manager ->
            val taskJpa = CleaningTaskJpa(
                zoneId = zoneId,
                title = title,
                plannedDate = plannedDate,
                estimatedMinutes = estimatedMinutes.value
            )

            manager.persist(taskJpa)
            manager.flush()

            val task: CleaningTask = taskJpa.toDomain()

            task
        }
    }

    override fun listByDate(date: LocalDate): List<CleaningTask>
    {
        return withEntityManager(factory)
        {
            manager ->
            val query = manager.createQuery(
                """
                select t
                from CleaningTaskJpa t
                where t.plannedDate = :date
                order by t.id
                """.trimIndent(),
                CleaningTaskJpa::class.java
            )

            query.setParameter("date", date)

            val jpaTasks: List<CleaningTaskJpa> = query.resultList
            val tasks = mutableListOf<CleaningTask>()

            for (jpaTask in jpaTasks)
            {
                val task = jpaTask.toDomain()
                tasks.add(task)
            }

            tasks
        }
    }

    override fun findTask(id: Long): CleaningTask?
    {
        return withEntityManager(factory)
        {
            manager ->
            val taskJpa: CleaningTaskJpa? = manager.find(CleaningTaskJpa::class.java, id)

            if (taskJpa == null)
            {
                null
            }
            else
            {
                taskJpa.toDomain()
            }
        }
    }

    override fun markDone(id: Long): CleaningTask?
    {
        return withTransaction(factory)
        {
            manager ->
            val query = manager.createQuery(
                """
                update CleaningTaskJpa t
                set t.status = :done,
                    t.completedAt = :completedAt
                where t.id = :id
                  and t.status = :planned
                """.trimIndent()
            )

            query.setParameter("done", "DONE")
            query.setParameter("completedAt", Instant.now())
            query.setParameter("id", id)
            query.setParameter("planned", "PLANNED")

            val changedRows: Int = query.executeUpdate()

            var result: CleaningTask? = null

            if (changedRows > 0)
            {
                val updatedTaskJpa: CleaningTaskJpa? = manager.find(CleaningTaskJpa::class.java, id)

                if (updatedTaskJpa != null)
                {
                    result = updatedTaskJpa.toDomain()
                }
            }

            result
        }
    }
}