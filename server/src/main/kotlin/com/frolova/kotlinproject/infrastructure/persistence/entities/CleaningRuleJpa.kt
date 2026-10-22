package com.frolova.kotlinproject.infrastructure.persistence.entities

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.LocalDate

@Entity
@Table(name = "cleaning_rules")
open class CleaningRuleJpa(
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    open var id: Long? = null,

    @field:Column(name = "zone_id", nullable = false)
    open var zoneId: Long = 0,

    @field:Column(name = "title", nullable = false, length = 120)
    open var title: String = "",

    @field:Column(name = "estimated_minutes", nullable = false)
    open var estimatedMinutes: Int = 0,

    @field:Column(name = "interval_days", nullable = false)
    open var intervalDays: Int = 0,

    @field:Column(name = "priority", nullable = false)
    open var priority: Int = 0,

    @field:Column(name = "next_due_date", nullable = false)
    open var nextDueDate: LocalDate = LocalDate.MIN
)