package com.frolova.kotlinproject.infrastructure.persistence.adapters

import com.frolova.kotlinproject.application.ports.out.PlanRepository
import com.frolova.kotlinproject.core.entities.Room
import com.frolova.kotlinproject.core.entities.Zone
import com.frolova.kotlinproject.infrastructure.persistence.Database
import com.frolova.kotlinproject.infrastructure.persistence.mappers.toRoom
import com.frolova.kotlinproject.infrastructure.persistence.mappers.toZone
import com.frolova.kotlinproject.infrastructure.persistence.query

class R2dbcPlanRepository(
    private val database: Database,
) : PlanRepository {
    override suspend fun listRooms(): List<Room> = database.read { it.query("SELECT id, name FROM rooms ORDER BY id", mapper = { row -> row.toRoom() }) }

    override suspend fun findRoom(id: Long): Room? = database.read { it.query("SELECT id, name FROM rooms WHERE id = $1", listOf(id)) { row -> row.toRoom() }.singleOrNull() }

    override suspend fun createRoom(name: String): Room =
        database.transaction {
            it.query("INSERT INTO rooms(name) VALUES ($1) RETURNING id, name", listOf(name)) { row -> row.toRoom() }.single()
        }

    override suspend fun listZones(roomId: Long): List<Zone> =
        database.read {
            it.query("SELECT id, room_id, name FROM zones WHERE room_id = $1 ORDER BY id", listOf(roomId)) { row -> row.toZone() }
        }

    override suspend fun findZone(id: Long): Zone? =
        database.read {
            it.query("SELECT id, room_id, name FROM zones WHERE id = $1", listOf(id)) { row -> row.toZone() }.singleOrNull()
        }

    override suspend fun createZone(
        roomId: Long,
        name: String,
    ): Zone =
        database.transaction {
            it.query("INSERT INTO zones(room_id, name) VALUES ($1, $2) RETURNING id, room_id, name", listOf(roomId, name)) { row -> row.toZone() }.single()
        }
}
