package com.frolova.kotlinproject.application.ports.out

import com.frolova.kotlinproject.core.entities.Room
import com.frolova.kotlinproject.core.entities.Zone

interface PlanRepository {
    suspend fun listRooms(): List<Room>

    suspend fun findRoom(id: Long): Room?

    suspend fun createRoom(name: String): Room

    suspend fun listZones(roomId: Long): List<Zone>

    suspend fun findZone(id: Long): Zone?

    suspend fun createZone(
        roomId: Long,
        name: String,
    ): Zone
}
