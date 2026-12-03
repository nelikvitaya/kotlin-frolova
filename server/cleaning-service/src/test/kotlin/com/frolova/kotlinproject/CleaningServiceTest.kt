package com.frolova.kotlinproject

import com.frolova.kotlinproject.core.exceptions.ConflictException
import com.frolova.kotlinproject.core.exceptions.NotFoundException
import com.frolova.kotlinproject.core.exceptions.ValidationException
import com.frolova.kotlinproject.core.valueobjects.statuses.TaskStatus
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CleaningServiceTest {
    @Test
    fun `generation preserves priority budget intervals and skipped rules`() =
        runTest {
            val fixture = CleaningFixture()
            fixture.tasks.create(1, "Manual", fixture.date, 15)
            val low = fixture.rules.create(1, "Low", 20, 7, 1, fixture.date)
            val high = fixture.rules.create(1, "High", 30, 7, 5, fixture.date)
            val result = fixture.planning.generate(fixture.date, 45)
            assertEquals(listOf("High"), result.createdTasks.map { it.title })
            assertEquals(listOf(low.id), result.skippedRules.map { it.id })
            assertEquals(45, result.scheduledMinutes)
            assertEquals(
                "2026-10-29",
                fixture.rules
                    .get(high.id)
                    .nextDueDate
                    .toString(),
            )
            assertEquals(
                fixture.date,
                fixture.rules
                    .get(low.id)
                    .nextDueDate
                    .toString(),
            )
            assertTrue(
                fixture.planning
                    .generate(fixture.date, 45)
                    .createdTasks
                    .isEmpty(),
            )
            assertEquals(
                listOf("Low"),
                fixture.planning
                    .generate("2026-10-23", 20)
                    .createdTasks
                    .map { it.title },
            )
        }

    @Test
    fun `completed task remains in plan and cannot be completed twice`() =
        runTest {
            val fixture = CleaningFixture()
            val task = fixture.tasks.create(1, "Wipe table", fixture.date, 15)
            assertEquals(TaskStatus.PLANNED, task.status)
            assertEquals(TaskStatus.DONE, fixture.tasks.complete(task.id).status)
            assertFailsWith<ConflictException> { fixture.tasks.complete(task.id) }
            assertEquals(
                TaskStatus.DONE,
                fixture.tasks
                    .listByDate(fixture.date)
                    .single()
                    .status,
            )
            assertFailsWith<NotFoundException> { fixture.tasks.complete(999) }
        }

    @Test
    fun `invalid rules dates duration and budgets are rejected`() =
        runTest {
            val fixture = CleaningFixture()
            assertFailsWith<ValidationException> { fixture.rules.create(1, "Rule", 20, 0, 1, fixture.date) }
            assertFailsWith<ValidationException> { fixture.rules.create(1, "Rule", 20, 7, 6, fixture.date) }
            assertFailsWith<ValidationException> { fixture.tasks.create(1, "Task", fixture.date, 0) }
            assertFailsWith<ValidationException> { fixture.tasks.create(1, "Task", "tomorrow", 15) }
            assertFailsWith<ValidationException> { fixture.planning.generate(fixture.date, 0) }
            assertFailsWith<ValidationException> { fixture.planning.generate(fixture.date, 1441) }
            assertFailsWith<NotFoundException> { fixture.rules.get(999) }
            assertFailsWith<NotFoundException> { fixture.tasks.create(999, "Task", fixture.date, 15) }
        }
}
