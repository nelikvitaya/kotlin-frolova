package com.frolova.kotlinproject.infrastructure.persistence

import jakarta.persistence.EntityManager
import jakarta.persistence.EntityManagerFactory
import jakarta.persistence.Persistence
import java.sql.SQLException
import javax.sql.DataSource

fun createEntityManagerFactory(
    dataSource: DataSource
): EntityManagerFactory
{
    val properties = mapOf(
        "hibernate.connection.datasource" to dataSource
    )

    val factory = Persistence.createEntityManagerFactory(
        "kotlinproject",
        properties
    )

    return factory
}

internal fun <T> withEntityManager(
    factory: EntityManagerFactory,
    action: (EntityManager) -> T
): T
{
    val manager = factory.createEntityManager()

    try
    {
        val result: T = action(manager)
        return result
    }
    finally
    {
        manager.close()
    }
}

internal fun <T> withTransaction(
    factory: EntityManagerFactory,
    action: (EntityManager) -> T
): T
{
    return withEntityManager(factory)
    {
        manager ->
        val transaction = manager.transaction

        transaction.begin()

        try
        {
            val result: T = action(manager)

            transaction.commit()

            result
        }
        catch (error: Throwable)
        {
            if (transaction.isActive)
            {
                transaction.rollback()
            }

            throw error
        }
    }
}

internal fun Throwable.hasSqlState(state: String): Boolean
{
    var current: Throwable? = this

    while (current != null)
    {
        if (current is SQLException)
        {
            if (current.sqlState == state)
            {
                return true
            }
        }

        current = current.cause
    }

    return false
}