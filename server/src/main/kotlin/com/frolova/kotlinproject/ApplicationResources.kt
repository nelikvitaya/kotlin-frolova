package com.frolova.kotlinproject

import com.frolova.kotlinproject.infrastructure.persistence.DatabaseSettings
import com.frolova.kotlinproject.infrastructure.persistence.createDataSource
import com.frolova.kotlinproject.infrastructure.persistence.createEntityManagerFactory
import com.frolova.kotlinproject.infrastructure.persistence.migrate
import com.zaxxer.hikari.HikariDataSource
import jakarta.persistence.EntityManagerFactory

class ApplicationResources internal constructor(
    private val dataSource: HikariDataSource,
    val entityManagerFactory: EntityManagerFactory
) : AutoCloseable
{
    override fun close()
    {
        dataSource.use {
            entityManagerFactory.close()
        }
    }

    companion object
    {
        fun create(
            settings: DatabaseSettings = DatabaseSettings.fromEnvironment()
        ): ApplicationResources
        {
            val dataSource = createDataSource(settings)

            try
            {
                migrate(dataSource)
                val entityManagerFactory = createEntityManagerFactory(dataSource)

                return ApplicationResources(dataSource, entityManagerFactory)
            }
            catch (error: Throwable)
            {
                try
                {
                    dataSource.close()
                }
                catch (closeError: Throwable)
                {
                    error.addSuppressed(closeError)
                }

                throw error
            }
        }
    }
}
