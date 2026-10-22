package com.frolova.kotlinproject

import com.frolova.kotlinproject.infrastructure.persistence.DatabaseSettings
import com.frolova.kotlinproject.infrastructure.persistence.JpaPlanRepository
import com.frolova.kotlinproject.infrastructure.persistence.JpaTaskRepository
import com.frolova.kotlinproject.infrastructure.persistence.JpaRuleRepository
import com.frolova.kotlinproject.infrastructure.persistence.JpaGenerationRepository
import com.frolova.kotlinproject.infrastructure.persistence.createDataSource
import com.frolova.kotlinproject.infrastructure.persistence.createEntityManagerFactory
import com.frolova.kotlinproject.infrastructure.persistence.isDatabaseReady
import com.frolova.kotlinproject.infrastructure.persistence.migrate
import com.frolova.kotlinproject.presentation.configureApi
import com.frolova.kotlinproject.application.services.PlanService
import com.frolova.kotlinproject.application.services.TaskService
import com.frolova.kotlinproject.application.services.RuleService
import com.frolova.kotlinproject.application.services.PlanningService
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty

fun main()
{
    val dataSource = createDataSource(DatabaseSettings.fromEnvironment())
    try
    {
        migrate(dataSource)
        val entityManagerFactory = createEntityManagerFactory(dataSource)
        try
        {
            val planService = PlanService(JpaPlanRepository(entityManagerFactory))
            val taskService = TaskService(JpaTaskRepository(entityManagerFactory), planService)
            val ruleService = RuleService(JpaRuleRepository(entityManagerFactory), planService)
            val planningService = PlanningService(JpaGenerationRepository(entityManagerFactory))
            val port = System.getenv("PORT")?.toIntOrNull() ?: 8080
            embeddedServer(Netty, port = port, host = "0.0.0.0")
            {
                configureApi(planService, taskService, ruleService, planningService)
                {
                    isDatabaseReady(entityManagerFactory)
                }
            }.start(wait = true)
        } finally
        {
            entityManagerFactory.close()
        }
    } finally
    {
        dataSource.close()
    }
}
