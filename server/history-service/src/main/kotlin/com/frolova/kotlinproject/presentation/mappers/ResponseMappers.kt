package com.frolova.kotlinproject.presentation.mappers

import com.frolova.kotlinproject.core.entities.CleaningHistory
import com.frolova.kotlinproject.core.entities.CleaningStatistics
import com.frolova.kotlinproject.presentation.dto.HistoryResponse
import com.frolova.kotlinproject.presentation.dto.StatisticsResponse

fun CleaningHistory.toResponse(): HistoryResponse = HistoryResponse(eventId.toString(), taskId, zoneId, title, estimatedMinutes, completedAt.toString())

fun CleaningStatistics.toResponse(): StatisticsResponse = StatisticsResponse(completedTasks, scheduledMinutesCompleted)
