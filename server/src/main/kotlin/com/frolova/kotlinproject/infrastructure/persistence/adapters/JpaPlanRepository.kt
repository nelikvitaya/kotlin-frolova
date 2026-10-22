package com.frolova.kotlinproject.infrastructure.persistence

import com.frolova.kotlinproject.application.ports.out.PlanRepository
import com.frolova.kotlinproject.core.entities.Room
import com.frolova.kotlinproject.core.entities.Zone
import com.frolova.kotlinproject.core.exceptions.ConflictException
import com.frolova.kotlinproject.infrastructure.persistence.entities.RoomJpa
import com.frolova.kotlinproject.infrastructure.persistence.entities.ZoneJpa
import com.frolova.kotlinproject.infrastructure.persistence.mappers.toDomain
import jakarta.persistence.EntityManagerFactory

class JpaPlanRepository(private val factory: EntityManagerFactory) : PlanRepository
{
    override fun listRooms(): List<Room>
    {
        return withEntityManager(factory)
        {
            manager ->
            val query = manager.createQuery(
                "select r from RoomJpa r order by r.id",
                RoomJpa::class.java
            )

            val roomEntities: List<RoomJpa> = query.resultList
            val rooms = mutableListOf<Room>()

            for (roomEntity in roomEntities)
            {
                val room: Room = roomEntity.toDomain()
                rooms.add(room)
            }

            rooms
        }
    }

    override fun findRoom(id: Long): Room?
    {
        return withEntityManager(factory)
        {
            manager ->
            val roomEntity: RoomJpa? = manager.find(RoomJpa::class.java, id)

            if (roomEntity == null)
            {
                null
            }
            else
            {
                roomEntity.toDomain()
            }
        }
    }

    override fun createRoom(name: String): Room
    {
        try {
            return withTransaction(factory)
            {
                manager ->
                val roomEntity = RoomJpa(name = name)

                manager.persist(roomEntity)
                manager.flush()

                val room: Room = roomEntity.toDomain()

                room
            }
        }
        catch (error: Exception)
        {
            if (error.hasSqlState("23505"))
            {
                throw ConflictException(
                    "room with such a name already exists",
                )
            }

            throw error
        }
    }

    override fun listZones(roomId: Long): List<Zone>
    {
        return withEntityManager(factory)
        {
            manager ->
            val query = manager.createQuery(
                """
                select z
                from ZoneJpa z
                where z.roomId = :roomId
                order by z.id
                """.trimIndent(),
                ZoneJpa::class.java
            )

            query.setParameter("roomId", roomId)

            val zoneEntities: List<ZoneJpa> = query.resultList
            val zones = mutableListOf<Zone>()

            for (zoneEntity in zoneEntities)
            {
                val zone: Zone = zoneEntity.toDomain()
                zones.add(zone)
            }

            zones
        }
    }

    override fun findZone(id: Long): Zone?
    {
        return withEntityManager(factory)
        {
            manager ->
            val zoneEntity: ZoneJpa? = manager.find(ZoneJpa::class.java, id)

            if (zoneEntity == null)
            {
                null
            }
            else
            {
                zoneEntity.toDomain()
            }
        }
    }

    override fun createZone(roomId: Long, name: String): Zone
    {
        try {
            return withTransaction(factory)
            {
                manager ->
                val zoneEntity = ZoneJpa(
                    roomId = roomId,
                    name = name
                )

                manager.persist(zoneEntity)
                manager.flush()

                val zone: Zone = zoneEntity.toDomain()

                zone
            }
        } catch (error: Exception) {
            if (error.hasSqlState("23505"))
            {
                throw ConflictException("zone with such a name already exists in this room",)
            }

            throw error
        }
    }
}