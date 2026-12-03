package com.frolova.kotlinproject

import com.frolova.kotlinproject.application.services.PlanningService
import com.frolova.kotlinproject.application.services.RuleService
import com.frolova.kotlinproject.application.services.TaskService
import com.frolova.kotlinproject.contracts.home.HomeCatalogGrpcKt
import com.frolova.kotlinproject.infrastructure.config.environmentInt
import com.frolova.kotlinproject.infrastructure.config.requiredEnvironment
import com.frolova.kotlinproject.infrastructure.grpc.GrpcZoneCatalogClient
import com.frolova.kotlinproject.infrastructure.lifecycle.runService
import com.frolova.kotlinproject.infrastructure.messaging.OutboxPublisher
import com.frolova.kotlinproject.infrastructure.messaging.createProducer
import com.frolova.kotlinproject.infrastructure.persistence.Database
import com.frolova.kotlinproject.infrastructure.persistence.adapters.R2dbcGenerationRepository
import com.frolova.kotlinproject.infrastructure.persistence.adapters.R2dbcRuleRepository
import com.frolova.kotlinproject.infrastructure.persistence.adapters.R2dbcTaskRepository
import com.frolova.kotlinproject.presentation.configureHttp
import com.frolova.kotlinproject.presentation.controllers.planningRoutes
import com.frolova.kotlinproject.presentation.controllers.ruleRoutes
import com.frolova.kotlinproject.presentation.controllers.taskRoutes
import io.grpc.ManagedChannelBuilder
import io.ktor.server.plugins.swagger.swaggerUI
import io.ktor.server.routing.routing
import java.time.Duration
import java.util.concurrent.TimeUnit

fun main() {
    val database = Database.create()
    val channel =
        ManagedChannelBuilder
            .forTarget(requiredEnvironment("HOME_GRPC_TARGET"))
            .usePlaintext()
            .disableRetry()
            .build()
    val producer = createProducer("cleaning-outbox")
    val zoneCatalog =
        GrpcZoneCatalogClient(
            HomeCatalogGrpcKt.HomeCatalogCoroutineStub(channel),
            environmentInt("GRPC_TIMEOUT_MS", 1200).toLong(),
            environmentInt("GRPC_ATTEMPTS", 2),
        )
    val tasks = TaskService(R2dbcTaskRepository(database), zoneCatalog)
    val rules = RuleService(R2dbcRuleRepository(database), zoneCatalog)
    val planning = PlanningService(R2dbcGenerationRepository(database))
    val publisher = OutboxPublisher(database, producer, requiredEnvironment("TASK_COMPLETED_TOPIC"))
    runService("cleaning-service", database, startBackground = publisher::start, closeClients = {
        try {
            producer.close(Duration.ofSeconds(3))
        } finally {
            channel.shutdown()
            if (!channel.awaitTermination(3, TimeUnit.SECONDS)) channel.shutdownNow()
        }
    }) { ready ->
        configureHttp(ready)
        routing {
            swaggerUI(path = "swagger", swaggerFile = "openapi/documentation.yaml")
            taskRoutes(tasks)
            ruleRoutes(rules)
            planningRoutes(planning)
        }
    }
}
