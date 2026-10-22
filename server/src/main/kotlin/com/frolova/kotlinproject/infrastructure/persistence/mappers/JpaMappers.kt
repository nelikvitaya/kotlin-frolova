package com.frolova.kotlinproject.infrastructure.persistence.mappers

import com.frolova.kotlinproject.core.entities.CleaningRule
import com.frolova.kotlinproject.core.entities.CleaningTask
import com.frolova.kotlinproject.core.entities.Room
import com.frolova.kotlinproject.core.entities.Zone
import com.frolova.kotlinproject.core.valueobjects.CleaningPriority
import com.frolova.kotlinproject.core.valueobjects.EstimatedMinutes
import com.frolova.kotlinproject.core.valueobjects.RepeatIntervalDays
import com.frolova.kotlinproject.core.valueobjects.statuses.TaskStatus
import com.frolova.kotlinproject.infrastructure.persistence.entities.CleaningRuleJpa
import com.frolova.kotlinproject.infrastructure.persistence.entities.CleaningTaskJpa
import com.frolova.kotlinproject.infrastructure.persistence.entities.RoomJpa
import com.frolova.kotlinproject.infrastructure.persistence.entities.ZoneJpa

fun RoomJpa.toDomain(): Room
{
    val roomId: Long = checkNotNull(this.id)

    val room = Room(
        id = roomId,
        name = this.name
    )

    return room
}

fun ZoneJpa.toDomain(): Zone
{
    val zoneId: Long = checkNotNull(this.id)

    val zone = Zone(
        id = zoneId,
        roomId = this.roomId,
        name = this.name
    )

    return zone
}

fun CleaningTaskJpa.toDomain(): CleaningTask
{
    val taskId: Long = checkNotNull(this.id)
    val duration: EstimatedMinutes = EstimatedMinutes.of(this.estimatedMinutes)
    val taskStatus: TaskStatus = TaskStatus.valueOf(this.status)

    val task = CleaningTask(
        id = taskId,
        zoneId = this.zoneId,
        title = this.title,
        plannedDate = this.plannedDate,
        estimatedMinutes = duration,
        status = taskStatus,
        completedAt = this.completedAt
    )

    return task
}

fun CleaningRuleJpa.toDomain(): CleaningRule
{
    val ruleId: Long = checkNotNull(this.id)
    val duration: EstimatedMinutes = EstimatedMinutes.of(this.estimatedMinutes)
    val interval: RepeatIntervalDays = RepeatIntervalDays.of(this.intervalDays)
    val cleaningPriority: CleaningPriority = CleaningPriority.of(this.priority)

    val rule = CleaningRule(
        id = ruleId,
        zoneId = this.zoneId,
        title = this.title,
        estimatedMinutes = duration,
        intervalDays = interval,
        priority = cleaningPriority,
        nextDueDate = this.nextDueDate
    )

    return rule
}