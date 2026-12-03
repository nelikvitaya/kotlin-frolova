package com.frolova.kotlinproject

import com.frolova.kotlinproject.application.ports.out.PlanRepository
import com.frolova.kotlinproject.application.services.PlanService
import com.frolova.kotlinproject.core.entities.Room
import com.frolova.kotlinproject.core.entities.Zone
import com.frolova.kotlinproject.core.exceptions.NotFoundException
import com.frolova.kotlinproject.core.exceptions.ValidationException
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PlanServiceTest {
    private class Fixture {
        val room = Room(1, "Kitchen")
        val zone = Zone(1, room.id, "Table")
        val repository = mockk<PlanRepository>()
        val service = PlanService(repository)

        init {
            coEvery { repository.findRoom(1) } returns room
            coEvery { repository.findRoom(999) } returns null
            coEvery { repository.findZone(1) } returns zone
            coEvery { repository.createRoom("Kitchen") } returns room
        }
    }

    @Test
    fun `room name is normalized before persistence`() =
        runTest {
            val fixture = Fixture()
            assertEquals(fixture.room, fixture.service.createRoom("  Kitchen  "))
            assertFailsWith<ValidationException> { fixture.service.createRoom("   ") }
            coVerify(exactly = 1) { fixture.repository.createRoom("Kitchen") }
            coVerify(exactly = 0) { fixture.repository.createRoom("   ") }
        }

    @Test
    fun `missing room and zone from another room are rejected`() =
        runTest {
            val fixture = Fixture()
            assertFailsWith<NotFoundException> { fixture.service.createZone(999, "Table") }
            coEvery { fixture.repository.findZone(2) } returns Zone(2, 2, "Sink")
            assertFailsWith<NotFoundException> { fixture.service.getZone(1, 2) }
            assertEquals(fixture.zone, fixture.service.getZone(1, 1))
        }
}
