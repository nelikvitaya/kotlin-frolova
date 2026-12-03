package com.frolova.kotlinproject.application.services

import com.frolova.kotlinproject.application.ports.out.HistoryRepository
import com.frolova.kotlinproject.application.services.utils.parseDate
import com.frolova.kotlinproject.contracts.events.TaskCompleted
import com.frolova.kotlinproject.core.entities.CleaningHistory
import com.frolova.kotlinproject.core.entities.CleaningStatistics
import com.frolova.kotlinproject.core.exceptions.ValidationException
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

class HistoryService(
    private val repository: HistoryRepository,
) {
    suspend fun record(event: TaskCompleted) {
        if (event.version != 1 || event.taskId <= 0 || event.zoneId <= 0 || event.title.isBlank() ||
            event.title.length > 120 || event.estimatedMinutes !in 1..240
        ) {
            throw ValidationException("Invalid task completion event")
        }
        val entry =
            try {
                CleaningHistory(
                    UUID.fromString(event.eventId),
                    event.taskId,
                    event.zoneId,
                    event.title,
                    event.estimatedMinutes,
                    Instant.parse(event.completedAt),
                )
            } catch (_: IllegalArgumentException) {
                throw ValidationException("Invalid completion event identifier")
            } catch (_: java.time.DateTimeException) {
                throw ValidationException("Invalid completion event timestamp")
            }
        repository.append(entry)
    }

    suspend fun list(
        from: String,
        to: String,
        limit: Int,
        offset: Int,
    ): List<CleaningHistory> {
        if (limit !in 1..100 || offset < 0) throw ValidationException("limit must be 1..100 and offset must be nonnegative")
        val (start, end) = period(from, to)
        return repository.list(start, end, limit, offset)
    }

    suspend fun statistics(
        from: String,
        to: String,
    ): CleaningStatistics {
        val (start, end) = period(from, to)
        return repository.statistics(start, end)
    }

    private fun period(
        from: String,
        to: String,
    ): Pair<Instant, Instant> {
        val start = parseDate(from)
        val end = parseDate(to)
        if (end.isBefore(start)) throw ValidationException("to must be on or after from")
        if (end == java.time.LocalDate.MAX) throw ValidationException("to is outside the supported range")
        return start.atStartOfDay().toInstant(ZoneOffset.UTC) to end.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC)
    }
}
