package com.frolova.kotlinproject.infrastructure.persistence.mappers

import com.frolova.kotlinproject.core.entities.CleaningHistory
import com.frolova.kotlinproject.infrastructure.persistence.int
import com.frolova.kotlinproject.infrastructure.persistence.long
import com.frolova.kotlinproject.infrastructure.persistence.string
import io.r2dbc.spi.Row
import java.time.OffsetDateTime
import java.util.UUID

fun Row.toHistory(): CleaningHistory =
    CleaningHistory(
        checkNotNull(get("event_id", UUID::class.java)),
        long("task_id"),
        long("zone_id"),
        string("title"),
        int("estimated_minutes"),
        checkNotNull(get("completed_at", OffsetDateTime::class.java)).toInstant(),
    )
