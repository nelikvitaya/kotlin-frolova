package com.frolova.kotlinproject.infrastructure.lifecycle

import com.frolova.kotlinproject.infrastructure.config.environmentInt
import com.frolova.kotlinproject.infrastructure.persistence.Database
import io.ktor.server.application.Application
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.slf4j.LoggerFactory
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean

fun runService(
    name: String,
    database: Database,
    startBackground: (CoroutineScope) -> Unit = {},
    stopAccepting: () -> Unit = {},
    closeClients: () -> Unit = {},
    module: Application.(suspend () -> Boolean) -> Unit,
) {
    val logger = LoggerFactory.getLogger(name)
    val stopping = AtomicBoolean(false)
    val stopped = CountDownLatch(1)
    val parentJob = SupervisorJob()
    val scope = CoroutineScope(parentJob + Dispatchers.Default)
    val server =
        embeddedServer(Netty, host = "0.0.0.0", port = environmentInt("PORT", 8080)) {
            module { !stopping.get() && database.ready() }
        }

    fun stop() {
        if (!stopping.compareAndSet(false, true)) return
        logger.info("Graceful shutdown started")
        try {
            runCatching { stopAccepting() }.onFailure { logger.error("gRPC shutdown failed", it) }
            runCatching { server.stop(1000, 8000) }.onFailure { logger.error("HTTP shutdown failed", it) }
            runBlocking {
                withTimeoutOrNull(8000) { parentJob.cancelAndJoin() }
            }
            runCatching { closeClients() }.onFailure { logger.error("Client shutdown failed", it) }
        } finally {
            runCatching { database.close() }.onFailure { logger.error("Database shutdown failed", it) }
            logger.info("Graceful shutdown completed")
            stopped.countDown()
        }
    }
    val hook = Thread({ stop() }, "$name-shutdown")
    Runtime.getRuntime().addShutdownHook(hook)
    try {
        server.start(wait = false)
        startBackground(scope)
        stopped.await()
    } finally {
        stop()
        runCatching { Runtime.getRuntime().removeShutdownHook(hook) }
    }
}
