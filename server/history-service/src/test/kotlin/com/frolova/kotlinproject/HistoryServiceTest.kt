package com.frolova.kotlinproject

import com.frolova.kotlinproject.application.ports.out.HistoryRepository
import com.frolova.kotlinproject.application.services.HistoryService
import com.frolova.kotlinproject.contracts.events.TaskCompleted
import com.frolova.kotlinproject.core.entities.CleaningHistory
import com.frolova.kotlinproject.core.exceptions.ValidationException
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class HistoryServiceTest {
    private class Fixture {
        val repository = mockk<HistoryRepository>()
        val service = HistoryService(repository)
        val event = TaskCompleted(UUID.randomUUID().toString(), 1, 1, "Wipe table", 15, "2026-10-22T10:00:00Z")
    }

    @Test
    fun `completion event becomes a history entry`() =
        runTest {
            val fixture = Fixture()
            val entry = slot<CleaningHistory>()
            coEvery { fixture.repository.append(capture(entry)) } just Runs
            fixture.service.record(fixture.event)
            assertEquals(1, entry.captured.taskId)
            assertEquals(Instant.parse(fixture.event.completedAt), entry.captured.completedAt)
        }

    @Test
    fun `invalid event and pagination never reach persistence`() =
        runTest {
            val fixture = Fixture()
            assertFailsWith<ValidationException> { fixture.service.record(fixture.event.copy(version = 99)) }
            assertFailsWith<ValidationException> { fixture.service.record(fixture.event.copy(completedAt = "bad")) }
            assertFailsWith<ValidationException> { fixture.service.record(fixture.event.copy(eventId = "bad")) }
            assertFailsWith<ValidationException> { fixture.service.list("2026-10-22", "2026-10-21", 50, 0) }
            assertFailsWith<ValidationException> { fixture.service.list("2026-10-22", "2026-10-22", 0, 0) }
            coVerify(exactly = 0) { fixture.repository.append(any()) }
        }
}
