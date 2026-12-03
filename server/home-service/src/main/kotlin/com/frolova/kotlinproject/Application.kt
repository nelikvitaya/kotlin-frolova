package com.frolova.kotlinproject

import com.frolova.kotlinproject.application.services.PlanService
import com.frolova.kotlinproject.infrastructure.config.environmentInt
import com.frolova.kotlinproject.infrastructure.lifecycle.runService
import com.frolova.kotlinproject.infrastructure.persistence.Database
import com.frolova.kotlinproject.infrastructure.persistence.adapters.R2dbcPlanRepository
import com.frolova.kotlinproject.presentation.configureHttp
import com.frolova.kotlinproject.presentation.controllers.planRoutes
import com.frolova.kotlinproject.presentation.grpc.HomeGrpcService
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder
import io.ktor.server.routing.routing
import java.util.concurrent.TimeUnit

fun main() {
    val database = Database.create()
    val plan = PlanService(R2dbcPlanRepository(database))
    val grpcServer = NettyServerBuilder.forPort(environmentInt("GRPC_PORT", 9090)).addService(HomeGrpcService(plan)).build()
    try {
        grpcServer.start()
        runService("home-service", database, stopAccepting = {
            grpcServer.shutdown()
            if (!grpcServer.awaitTermination(8, TimeUnit.SECONDS)) grpcServer.shutdownNow()
        }) { ready ->
            configureHttp(ready)
            routing { planRoutes(plan) }
        }
    } finally {
        grpcServer.shutdownNow()
        database.close()
    }
}
