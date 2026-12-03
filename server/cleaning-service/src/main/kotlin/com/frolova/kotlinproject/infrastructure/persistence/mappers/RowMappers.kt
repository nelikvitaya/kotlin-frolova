package com.frolova.kotlinproject.infrastructure.persistence.mappers

import com.frolova.kotlinproject.core.entities.CleaningRule
import com.frolova.kotlinproject.core.entities.CleaningTask
import com.frolova.kotlinproject.core.valueobjects.CleaningPriority
import com.frolova.kotlinproject.core.valueobjects.EstimatedMinutes
import com.frolova.kotlinproject.core.valueobjects.RepeatIntervalDays
import com.frolova.kotlinproject.core.valueobjects.statuses.TaskStatus
import com.frolova.kotlinproject.infrastructure.persistence.int
import com.frolova.kotlinproject.infrastructure.persistence.long
import com.frolova.kotlinproject.infrastructure.persistence.string
import io.r2dbc.spi.Row
import java.time.LocalDate
import java.time.OffsetDateTime

fun Row.toTask(): CleaningTask =
    CleaningTask(
        long("id"),
        long("zone_id"),
        string("title"),
        checkNotNull(get("planned_date", LocalDate::class.java)),
        EstimatedMinutes.of(int("estimated_minutes")),
        TaskStatus.valueOf(string("status")),
        get("completed_at", OffsetDateTime::class.java)?.toInstant(),
    )

fun Row.toRule(): CleaningRule =
    CleaningRule(
        long("id"),
        long("zone_id"),
        string("title"),
        EstimatedMinutes.of(int("estimated_minutes")),
        RepeatIntervalDays.of(int("interval_days")),
        CleaningPriority.of(int("priority")),
        checkNotNull(get("next_due_date", LocalDate::class.java)),
    )
