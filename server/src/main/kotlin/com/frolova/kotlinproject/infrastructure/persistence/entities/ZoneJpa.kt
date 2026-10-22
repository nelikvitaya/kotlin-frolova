package com.frolova.kotlinproject.infrastructure.persistence.entities

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table

@Entity
@Table(name = "zones")
open class ZoneJpa(
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    open var id: Long? = null,

    @field:Column(name = "room_id", nullable = false)
    open var roomId: Long = 0,

    @field:Column(name = "name", nullable = false, length = 80)
    open var name: String = ""
)