package com.frolova.kotlinproject.application.ports.out

import com.frolova.kotlinproject.core.entities.CleaningHistory
import com.frolova.kotlinproject.core.entities.CleaningStatistics
import java.time.Instant

interface HistoryRepository {
    suspend fun append(entry: CleaningHistory)

    suspend fun list(
        from: Instant,
        until: Instant,
        limit: Int,
        offset: Int,
    ): List<CleaningHistory>

    suspend fun statistics(
        from: Instant,
        until: Instant,
    ): CleaningStatistics
}
