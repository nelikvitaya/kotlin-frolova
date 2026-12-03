package com.frolova.kotlinproject.infrastructure.persistence

import com.frolova.kotlinproject.infrastructure.config.requiredEnvironment
import io.r2dbc.pool.ConnectionPool
import io.r2dbc.pool.ConnectionPoolConfiguration
import io.r2dbc.spi.Connection
import io.r2dbc.spi.ConnectionFactories
import io.r2dbc.spi.ConnectionFactoryOptions
import io.r2dbc.spi.Row
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.reactor.awaitSingle
import kotlinx.coroutines.reactor.awaitSingleOrNull
import kotlinx.coroutines.withContext
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import java.time.Duration

class Database private constructor(
    private val pool: ConnectionPool,
) : AutoCloseable {
    suspend fun <T> read(action: suspend (Connection) -> T): T {
        val connection = pool.create().awaitSingle()
        try {
            return action(connection)
        } finally {
            withContext(NonCancellable) { Mono.from(connection.close()).awaitSingleOrNull() }
        }
    }

    suspend fun <T> transaction(action: suspend (Connection) -> T): T =
        read { connection ->
            Mono.from(connection.beginTransaction()).awaitSingleOrNull()
            try {
                val result = action(connection)
                Mono.from(connection.commitTransaction()).awaitSingleOrNull()
                result
            } catch (error: Throwable) {
                withContext(NonCancellable) {
                    try {
                        Mono.from(connection.rollbackTransaction()).awaitSingleOrNull()
                    } catch (rollbackError: Throwable) {
                        error.addSuppressed(rollbackError)
                    }
                }
                throw error
            }
        }

    suspend fun ready(): Boolean = read { connection -> connection.query("SELECT 1") { it.int("?column?") }.single() == 1 }

    override fun close() {
        pool.disposeLater().block(Duration.ofSeconds(5))
    }

    companion object {
        fun create(
            url: String = requiredEnvironment("DATABASE_URL"),
            user: String = requiredEnvironment("DATABASE_USER"),
            password: String = requiredEnvironment("DATABASE_PASSWORD"),
        ): Database {
            val options =
                ConnectionFactoryOptions
                    .parse(url)
                    .mutate()
                    .option(ConnectionFactoryOptions.USER, user)
                    .option(ConnectionFactoryOptions.PASSWORD, password)
                    .option(ConnectionFactoryOptions.CONNECT_TIMEOUT, Duration.ofSeconds(3))
                    .build()
            val configuration =
                ConnectionPoolConfiguration
                    .builder(ConnectionFactories.get(options))
                    .initialSize(0)
                    .maxSize(10)
                    .maxAcquireTime(Duration.ofSeconds(3))
                    .maxCreateConnectionTime(Duration.ofSeconds(3))
                    .maxValidationTime(Duration.ofSeconds(2))
                    .build()
            return Database(ConnectionPool(configuration))
        }
    }
}

suspend fun <T : Any> Connection.query(
    sql: String,
    parameters: List<Any> = emptyList(),
    mapper: (Row) -> T,
): List<T> {
    val statement = createStatement(sql)
    parameters.forEachIndexed { index, value -> statement.bind(index, value) }
    return Flux
        .from(statement.execute())
        .concatMap { result -> result.map { row, _ -> mapper(row) } }
        .collectList()
        .awaitSingle()
}

suspend fun Connection.execute(
    sql: String,
    parameters: List<Any> = emptyList(),
): Long {
    val statement = createStatement(sql)
    parameters.forEachIndexed { index, value -> statement.bind(index, value) }
    return Flux
        .from(statement.execute())
        .concatMap { it.rowsUpdated }
        .reduce(0L, Long::plus)
        .awaitSingle()
}

fun Row.long(name: String): Long = checkNotNull(get(name, Long::class.javaObjectType))

fun Row.int(name: String): Int = checkNotNull(get(name, Int::class.javaObjectType))

fun Row.string(name: String): String = checkNotNull(get(name, String::class.java))
