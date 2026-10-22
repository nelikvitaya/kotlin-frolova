package com.frolova.kotlinproject.application.ports.out

import com.frolova.kotlinproject.core.entities.Room
import com.frolova.kotlinproject.core.entities.Zone

interface PlanRepository
{
    fun listRooms(): List<Room>

    fun findRoom(id: Long): Room?

    fun createRoom(name: String): Room

    fun listZones(roomId: Long): List<Zone>

    fun findZone(id: Long): Zone?

    fun createZone(roomId: Long, name: String): Zone
}