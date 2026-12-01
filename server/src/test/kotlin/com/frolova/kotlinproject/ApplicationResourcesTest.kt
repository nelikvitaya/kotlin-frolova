package com.frolova.kotlinproject

import com.frolova.kotlinproject.infrastructure.persistence.DatabaseSettings
import com.frolova.kotlinproject.infrastructure.persistence.createDataSource
import com.frolova.kotlinproject.infrastructure.persistence.createEntityManagerFactory
import com.frolova.kotlinproject.infrastructure.persistence.migrate
import com.zaxxer.hikari.HikariDataSource
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.Runs
import io.mockk.verify
import io.mockk.verifyOrder
import jakarta.persistence.EntityManagerFactory
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class ApplicationResourcesTest
{
    @Test
    fun `resources close JPA before the connection pool`()
    {
        val dataSource = mockk<HikariDataSource>()
        val factory = mockk<EntityManagerFactory>()
        every { factory.close() } just Runs
        every { dataSource.close() } just Runs

        ApplicationResources(dataSource, factory).use { resources ->
            assertSame(factory, resources.entityManagerFactory)
        }

        verifyOrder {
            factory.close()
            dataSource.close()
        }
        verify(exactly = 1) { factory.close() }
        verify(exactly = 1) { dataSource.close() }
    }

    @Test
    fun `connection pool closes even when JPA close fails`()
    {
        val dataSource = mockk<HikariDataSource>()
        val factory = mockk<EntityManagerFactory>()
        val failure = IllegalStateException("JPA cleanup failed")
        every { factory.close() } throws failure
        every { dataSource.close() } just Runs

        val thrown = assertFailsWith<IllegalStateException> {
            ApplicationResources(dataSource, factory).close()
        }

        assertSame(failure, thrown)
        verify(exactly = 1) { dataSource.close() }
    }

    @Test
    fun `failed migration closes the pool before startup returns an error`()
    {
        mockkStatic(::createDataSource, ::migrate, ::createEntityManagerFactory) {
            val settings = DatabaseSettings("jdbc:postgresql://localhost/test", "test", "test")
            val dataSource = mockk<HikariDataSource>()
            val failure = IllegalStateException("Migration failed")
            every { createDataSource(settings) } returns dataSource
            every { migrate(dataSource) } throws failure
            every { dataSource.close() } just Runs

            val thrown = assertFailsWith<IllegalStateException> {
                ApplicationResources.create(settings)
            }

            assertSame(failure, thrown)
            verify(exactly = 1) { dataSource.close() }
            verify(exactly = 0) { createEntityManagerFactory(any()) }
        }
    }
}
