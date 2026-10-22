package com.frolova.kotlinproject.infrastructure.persistence

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import jakarta.persistence.EntityManagerFactory
import org.flywaydb.core.Flyway
import javax.sql.DataSource

data class DatabaseSettings(
    val url: String,
    val user: String,
    val password: String
)
{
    companion object
    {
        fun fromEnvironment(): DatabaseSettings
        {
            val url = required("DATABASE_URL")
            val user = required("DATABASE_USER")
            val password = required("DATABASE_PASSWORD")

            val settings = DatabaseSettings(
                url = url,
                user = user,
                password = password
            )

            return settings
        }

        private fun required(name: String): String
        {
            val value: String? = System.getenv(name)

            if (value == null || value.isBlank())
            {
                error("set the $name environment variable")
            }

            return value
        }
    }
}

fun createDataSource(settings: DatabaseSettings): HikariDataSource
{
    val config = HikariConfig()

    config.jdbcUrl = settings.url
    config.username = settings.user
    config.password = settings.password
    config.maximumPoolSize = 5
    config.connectionTimeout = 10_000
    config.poolName = "kotlinproject-db"

    val dataSource = HikariDataSource(config)

    return dataSource
}

fun migrate(dataSource: DataSource)
{
    val configuration = Flyway.configure()

    configuration.dataSource(dataSource)

    val flyway = configuration.load()

    flyway.migrate()
}

fun isDatabaseReady(factory: EntityManagerFactory): Boolean
{
    try
    {
        withEntityManager(factory)
        {
            manager ->
            val query = manager.createQuery(
                "select count(r) from RoomJpa r",
                Long::class.javaObjectType
            )

            query.singleResult
        }

        return true
    }
    catch (_: Exception)
    {
        return false
    }
}