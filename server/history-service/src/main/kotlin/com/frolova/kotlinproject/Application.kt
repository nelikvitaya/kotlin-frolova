package com.frolova.kotlinproject

import com.frolova.kotlinproject.application.services.HistoryService
import com.frolova.kotlinproject.infrastructure.config.requiredEnvironment
import com.frolova.kotlinproject.infrastructure.lifecycle.runService
import com.frolova.kotlinproject.infrastructure.messaging.HistoryConsumer
import com.frolova.kotlinproject.infrastructure.messaging.createProducer
import com.frolova.kotlinproject.infrastructure.persistence.Database
import com.frolova.kotlinproject.infrastructure.persistence.adapters.R2dbcHistoryRepository
import com.frolova.kotlinproject.presentation.configureHttp
import com.frolova.kotlinproject.presentation.controllers.historyRoutes
import io.ktor.server.routing.routing
import java.time.Duration

fun main() {
    val database = Database.create()
    val producer = createProducer("history-dead-letter")
    val service = HistoryService(R2dbcHistoryRepository(database))
    val consumer = HistoryConsumer(service, producer, requiredEnvironment("TASK_COMPLETED_TOPIC"), requiredEnvironment("TASK_COMPLETED_DLQ"))
    runService(
        "history-service",
        database,
        startBackground = consumer::start,
        closeClients = { producer.close(Duration.ofSeconds(3)) },
    ) { ready ->
        configureHttp(ready)
        routing { historyRoutes(service) }
    }
}
