package com.frolova.kotlinproject.infrastructure.persistence.entities

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.time.LocalDate

@Entity
@Table(name = "cleaning_tasks")
open class CleaningTaskJpa(
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    open var id: Long? = null,

    @field:Column(name = "zone_id", nullable = false)
    open var zoneId: Long = 0,

    @field:Column(name = "title", nullable = false, length = 120)
    open var title: String = "",

    @field:Column(name = "planned_date", nullable = false)
    open var plannedDate: LocalDate = LocalDate.MIN,

    @field:Column(name = "estimated_minutes", nullable = false)
    open var estimatedMinutes: Int = 0,

    @field:Column(name = "status", nullable = false, length = 16)
    open var status: String = "PLANNED",

    @field:Column(name = "completed_at", columnDefinition = "timestamptz")
    open var completedAt: Instant? = null,

    @field:Column(name = "rule_id")
    open var ruleId: Long? = null
)