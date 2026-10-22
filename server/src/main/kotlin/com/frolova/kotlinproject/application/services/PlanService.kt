package com.frolova.kotlinproject.application.services

import com.frolova.kotlinproject.application.ports.out.PlanRepository
import com.frolova.kotlinproject.application.services.utils.normalizedName
import com.frolova.kotlinproject.application.services.utils.positiveId
import com.frolova.kotlinproject.core.entities.Room
import com.frolova.kotlinproject.core.entities.Zone
import com.frolova.kotlinproject.core.exceptions.NotFoundException

class PlanService(private val repository: PlanRepository)
{
    private fun requireRoom(roomId: Long): Room
    {
        positiveId(roomId, "roomId")

        val room : Room? = repository.findRoom(roomId)

        if (room == null)
        {
            throw NotFoundException("room $roomId not found")
        }

        return room
    }

    fun listRooms(): List<Room>
    {
        return repository.listRooms()
    }

    fun getRoom(roomId: Long): Room
    {
        return requireRoom(roomId)
    }

    fun createRoom(name: String): Room
    {
        val cleanName = normalizedName(name, "room's name", 80)

        return repository.createRoom(cleanName)
    }

    fun listZones(roomId: Long): List<Zone>
    {
        requireRoom(roomId)

        return repository.listZones(roomId)
    }

    fun createZone(roomId: Long, name: String): Zone
    {
        requireRoom(roomId)

        val cleanName = normalizedName(name, "zone's name", 80)

        return repository.createZone(roomId, cleanName)
    }

    fun requireZone(zoneId: Long): Zone
    {
        positiveId(zoneId, "zoneId")

        val zone: Zone? = repository.findZone(zoneId)

        if (zone == null)
        {
            throw NotFoundException("zone $zoneId not found")
        }

        return zone
    }

    fun getZone(roomId: Long, zoneId: Long): Zone
    {
        requireRoom(roomId)

        val zone = requireZone(zoneId)

        if (zone.roomId != roomId)
        {
            throw NotFoundException("zone $zoneId not found in room $roomId")
        }

        return zone
    }
}