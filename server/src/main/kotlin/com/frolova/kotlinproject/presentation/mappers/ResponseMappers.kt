package com.frolova.kotlinproject.presentation.mappers

import com.frolova.kotlinproject.core.entities.CleaningTask
import com.frolova.kotlinproject.core.entities.CleaningRule
import com.frolova.kotlinproject.application.dto.GenerationResultDto
import com.frolova.kotlinproject.core.entities.Room
import com.frolova.kotlinproject.core.entities.Zone
import com.frolova.kotlinproject.presentation.dto.RoomResponse
import com.frolova.kotlinproject.presentation.dto.ZoneResponse
import com.frolova.kotlinproject.presentation.dto.TaskResponse
import com.frolova.kotlinproject.presentation.dto.RuleResponse
import com.frolova.kotlinproject.presentation.dto.GenerationResponse

fun Room.toResponse(): RoomResponse
{
    return RoomResponse(id, name)
}

fun Zone.toResponse(): ZoneResponse
{
    return ZoneResponse(id, roomId, name)
}

fun CleaningTask.toResponse(): TaskResponse
{
    return TaskResponse(id, zoneId, title, plannedDate.toString(), estimatedMinutes.value, status.name, completedAt?.toString())
}

fun CleaningRule.toResponse(): RuleResponse
{
    return RuleResponse(id, zoneId, title, estimatedMinutes.value, intervalDays.value, priority.value, nextDueDate.toString())
}

fun GenerationResultDto.toResponse(): GenerationResponse {
    val taskResponses: List<TaskResponse> = createdTasks.map{ task ->
        task.toResponse()
    }

    val ruleResponses: List<RuleResponse> = skippedRules.map { rule ->
        rule.toResponse()
    }

    return GenerationResponse(
        date.toString(),
        budgetMinutes,
        scheduledMinutes,
        taskResponses,
        ruleResponses
    )
}