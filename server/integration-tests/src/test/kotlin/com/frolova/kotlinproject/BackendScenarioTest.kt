package com.frolova.kotlinproject

import com.frolova.kotlinproject.infrastructure.persistence.Database
import com.frolova.kotlinproject.infrastructure.persistence.execute
import com.frolova.kotlinproject.infrastructure.persistence.long
import com.frolova.kotlinproject.infrastructure.persistence.query
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.apache.kafka.clients.admin.AdminClient
import org.apache.kafka.clients.consumer.KafkaConsumer
import org.apache.kafka.clients.producer.KafkaProducer
import org.apache.kafka.clients.producer.ProducerRecord
import org.apache.kafka.common.TopicPartition
import org.apache.kafka.common.serialization.StringDeserializer
import org.apache.kafka.common.serialization.StringSerializer
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.MethodOrderer
import org.junit.jupiter.api.Order
import org.junit.jupiter.api.TestMethodOrder
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

@TestMethodOrder(MethodOrderer.OrderAnnotation::class)
class BackendScenarioTest {
    @Test
    @Order(1)
    fun `room rule generation completion Kafka and history form a complete scenario`() {
        val zoneId = createZone()
        post("/api/tasks", """{"zoneId":$zoneId,"title":"Manual","plannedDate":"2035-06-01","estimatedMinutes":15}""", 201)
        val low = post("/api/rules", rule(zoneId, "Low", 20, 1, "2035-06-01"), 201).id()
        val high = post("/api/rules", rule(zoneId, "High", 30, 5, "2035-06-01"), 201).id()
        val result = post("/api/plans/generate", """{"date":"2035-06-01","budgetMinutes":45}""", 200)
        assertEquals(45, result["scheduledMinutes"]!!.jsonPrimitive.int)
        val task = result["createdTasks"]!!.jsonArray.single().jsonObject
        assertEquals("High", task["title"]!!.jsonPrimitive.content)
        assertEquals(
            low,
            result["skippedRules"]!!
                .jsonArray
                .single()
                .jsonObject
                .id(),
        )
        assertEquals("2035-06-08", get("/api/rules/$high").jsonObject["nextDueDate"]!!.jsonPrimitive.content)
        val repeat = post("/api/plans/generate", """{"date":"2035-06-01","budgetMinutes":45}""", 200)
        assertTrue(repeat["createdTasks"]!!.jsonArray.isEmpty())
        val next = post("/api/plans/generate", """{"date":"2035-06-02","budgetMinutes":20}""", 200)
        assertEquals(
            "Low",
            next["createdTasks"]!!
                .jsonArray
                .single()
                .jsonObject["title"]!!
                .jsonPrimitive.content,
        )
        patch("/api/tasks/${task.id()}/complete", 200)
        patch("/api/tasks/${task.id()}/complete", 409)
        eventually {
            assertTrue(history().any { it.jsonObject["taskId"]!!.jsonPrimitive.long == task.id() })
        }
        val stats = get("/api/statistics?from=2000-01-01&to=2099-12-31").jsonObject
        assertEquals(1, stats["completedTasks"]!!.jsonPrimitive.int)
        assertEquals(30, stats["scheduledMinutesCompleted"]!!.jsonPrimitive.int)
        post("/api/tasks", """{"zoneId":$zoneId,"title":"Bad","plannedDate":"2035-06-01","estimatedMinutes":0}""", 400)
        post("/api/tasks", """{"zoneId":999999,"title":"Missing","plannedDate":"2035-06-01","estimatedMinutes":15}""", 404)
        get("/api/rules/999999", 404)
        assertEquals("1|true", sql("home", "SELECT version || '|' || success FROM flyway_schema_history ORDER BY installed_rank LIMIT 1"))
    }

    @Test
    @Order(2)
    fun `home outage returns a bounded dependency error without creating a task and recovers`() {
        val zoneId = createZone()
        val before = get("/api/tasks?date=2035-07-01").jsonArray.size
        compose("stop", "home-service")
        try {
            val start = System.nanoTime()
            val response =
                http.send(
                    request("POST", "/api/tasks", """{"zoneId":$zoneId,"title":"Unavailable","plannedDate":"2035-07-01","estimatedMinutes":15}"""),
                    HttpResponse.BodyHandlers.ofString(),
                )
            assertTrue(response.statusCode() in setOf(503, 504), response.body())
            assertTrue(response.body().contains("DEPENDENCY_"))
            assertTrue(Duration.ofNanos(System.nanoTime() - start).seconds < 8)
            assertEquals(before, get("/api/tasks?date=2035-07-01").jsonArray.size)
        } finally {
            compose("start", "home-service")
            eventually { get("/health/home") }
        }
        eventually {
            post("/api/tasks", """{"zoneId":$zoneId,"title":"Recovered","plannedDate":"2035-07-01","estimatedMinutes":15}""", 201)
        }
    }

    @Test
    @Order(3)
    fun `Kafka outage keeps completion in outbox and delivers it after recovery`() {
        val zoneId = createZone()
        val task = post("/api/tasks", """{"zoneId":$zoneId,"title":"Offline Kafka","plannedDate":"2035-08-01","estimatedMinutes":15}""", 201)
        compose("stop", "kafka")
        try {
            patch("/api/tasks/${task.id()}/complete", 200)
            assertEquals("1", sql("cleaning", "SELECT COUNT(*) FROM outbox WHERE task_id = ${task.id()} AND sent_at IS NULL"))
            assertEquals("DONE", get("/api/tasks/${task.id()}").jsonObject["status"]!!.jsonPrimitive.content)
        } finally {
            compose("start", "kafka")
        }
        eventually(90) { assertTrue(history().any { it.jsonObject["taskId"]!!.jsonPrimitive.long == task.id() }) }
        eventually { assertEquals("1", sql("cleaning", "SELECT COUNT(*) FROM outbox WHERE task_id = ${task.id()} AND sent_at IS NOT NULL")) }
    }

    @Test
    @Order(4)
    fun `duplicate Kafka event does not duplicate history or statistics`() {
        val entry = history().first().jsonObject
        val before = get("/api/statistics?from=2000-01-01&to=2099-12-31")
        val lastOffset =
            producer().use { producer ->
                (1..3).map { producer.send(ProducerRecord("task-completed-v1", entry["taskId"]!!.jsonPrimitive.content, entry.toString())).get(10, TimeUnit.SECONDS).offset() }.last()
            }
        AdminClient.create(mapOf("bootstrap.servers" to "localhost:19094")).use { admin ->
            eventually {
                val offsets = admin.listConsumerGroupOffsets("cleaning-history-v1").partitionsToOffsetAndMetadata().get(5, TimeUnit.SECONDS)
                assertTrue((offsets[TopicPartition("task-completed-v1", 0)]?.offset() ?: 0) > lastOffset)
            }
        }
        val taskId = entry["taskId"]!!.jsonPrimitive.long
        eventually { assertEquals("1", sql("history", "SELECT COUNT(*) FROM cleaning_history WHERE task_id = $taskId")) }
        assertEquals(before, get("/api/statistics?from=2000-01-01&to=2099-12-31"))
    }

    @Test
    @Order(5)
    fun `concurrent generation and completion create no duplicates`() {
        val zoneId = createZone()
        post("/api/rules", rule(zoneId, "Concurrent", 30, 5, "2035-05-01"), 201)
        val payload = """{"date":"2035-05-01","budgetMinutes":30}"""
        val responses =
            (1..4)
                .map { http.sendAsync(request("POST", "/api/plans/generate", payload), HttpResponse.BodyHandlers.ofString()) }
                .map { it.get(15, TimeUnit.SECONDS) }
        assertTrue(responses.all { it.statusCode() == 200 })
        val tasks = get("/api/tasks?date=2035-05-01").jsonArray
        assertEquals(1, tasks.size)
        val taskId = tasks.single().jsonObject.id()
        val completed =
            (1..4)
                .map { http.sendAsync(request("PATCH", "/api/tasks/$taskId/complete"), HttpResponse.BodyHandlers.ofString()) }
                .map { it.get(15, TimeUnit.SECONDS).statusCode() }
        assertEquals(1, completed.count { it == 200 })
        assertEquals(3, completed.count { it == 409 })
        assertEquals("1", sql("cleaning", "SELECT COUNT(*) FROM outbox WHERE task_id = $taskId"))
    }

    @Test
    @Order(6)
    fun `R2DBC transaction rolls back task and event together`() =
        runBlocking {
            val database = Database.create("r2dbc:postgresql://localhost:15433/cleaning", "cleaning_app", System.getenv("CLEANING_DB_PASSWORD") ?: "cleaning_local")
            val title = "Rollback-${UUID.randomUUID()}"
            database.use {
                assertFailsWith<IllegalStateException> {
                    database.transaction { connection ->
                        val id =
                            connection
                                .query(
                                    """
                                    INSERT INTO cleaning_tasks(zone_id, title, planned_date, estimated_minutes)
                                    VALUES (1, $1, DATE '2035-09-01', 15) RETURNING id
                                    """.trimIndent(),
                                    listOf(title),
                                ) { it.long("id") }
                                .single()
                        connection.execute("INSERT INTO outbox(event_id, task_id, payload) VALUES ($1, $2, $3)", listOf(UUID.randomUUID(), id, title))
                        error("Simulated failure")
                    }
                }
                assertEquals(0, database.read { it.query("SELECT COUNT(*) AS count FROM cleaning_tasks WHERE title = $1", listOf(title)) { row -> row.long("count") }.single() })
                assertEquals(0, database.read { it.query("SELECT COUNT(*) AS count FROM outbox WHERE payload = $1", listOf(title)) { row -> row.long("count") }.single() })
            }
        }

    @Test
    @Order(7)
    fun `malformed event reaches dead letter topic and consumer continues`() {
        val key = UUID.randomUUID().toString()
        producer().use { it.send(ProducerRecord("task-completed-v1", key, "not-json")).get(10, TimeUnit.SECONDS) }
        KafkaConsumer<String, String>(
            mapOf<String, Any>(
                "bootstrap.servers" to "localhost:19094",
                "group.id" to UUID.randomUUID().toString(),
                "key.deserializer" to StringDeserializer::class.java.name,
                "value.deserializer" to StringDeserializer::class.java.name,
                "auto.offset.reset" to "earliest",
                "enable.auto.commit" to false,
            ),
        ).use { consumer ->
            consumer.subscribe(listOf("task-completed-dlq"))
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30)
            var found = false
            while (!found && System.nanoTime() < deadline) found = consumer.poll(Duration.ofMillis(500)).any { it.key() == key }
            assertTrue(found)
        }
        val task = post("/api/tasks", """{"zoneId":${createZone()},"title":"After bad event","plannedDate":"2035-09-02","estimatedMinutes":15}""", 201)
        patch("/api/tasks/${task.id()}/complete", 200)
        eventually { assertTrue(history().any { it.jsonObject["taskId"]!!.jsonPrimitive.long == task.id() }) }
    }

    companion object {
        private val project = "cleaning-e2e-${System.currentTimeMillis()}"
        private val http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build()
        private const val BASE = "http://localhost:18080"

        @JvmStatic
        @BeforeAll
        fun startBackend() {
            try {
                compose("up", "-d", "--no-build")
                eventually(120) {
                    get("/health/home")
                    get("/health/cleaning")
                    get("/health/history")
                }
            } catch (error: Throwable) {
                runCatching { compose("logs", "--tail=100") }
                runCatching { compose("down", "-v", "--remove-orphans") }
                throw error
            }
        }

        @JvmStatic
        @AfterAll
        fun stopBackend() {
            try {
                compose("stop", "home-service", "cleaning-service", "history-service")
                for (service in listOf("home-service", "cleaning-service", "history-service")) {
                    val logs = compose("logs", "--no-color", service)
                    assertTrue(logs.contains("Graceful shutdown completed"), "$service did not finish graceful shutdown")
                }
            } finally {
                compose("down", "-v", "--remove-orphans")
            }
        }

        private fun compose(vararg args: String): String {
            val process =
                ProcessBuilder(listOf("docker", "compose", "-p", project, "-f", "compose.yaml", "-f", "compose.test.yaml") + args)
                    .redirectErrorStream(true)
                    .start()
            val output = process.inputStream.bufferedReader().readText()
            check(process.waitFor() == 0) { output }
            return output
        }

        private fun request(
            method: String,
            path: String,
            body: String? = null,
        ): HttpRequest =
            HttpRequest
                .newBuilder(URI.create(BASE + path))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .method(method, body?.let(HttpRequest.BodyPublishers::ofString) ?: HttpRequest.BodyPublishers.noBody())
                .build()

        private fun call(
            method: String,
            path: String,
            body: String? = null,
            status: Int = 200,
        ): JsonElement {
            val response = http.send(request(method, path, body), HttpResponse.BodyHandlers.ofString())
            assertEquals(status, response.statusCode(), "$method $path: ${response.body()}")
            return Json.parseToJsonElement(response.body())
        }

        private fun get(
            path: String,
            status: Int = 200,
        ): JsonElement = call("GET", path, status = status)

        private fun post(
            path: String,
            body: String,
            status: Int,
        ): JsonObject = call("POST", path, body, status).jsonObject

        private fun patch(
            path: String,
            status: Int,
        ): JsonObject = call("PATCH", path, status = status).jsonObject

        private fun JsonObject.id(): Long = getValue("id").jsonPrimitive.long

        private fun history(): JsonArray = get("/api/history?from=2000-01-01&to=2099-12-31&limit=100").jsonArray

        private fun createZone(): Long {
            val name = "Kitchen-${UUID.randomUUID()}"
            val room = post("/api/rooms", """{"name":"$name"}""", 201)
            post("/api/rooms", """{"name":"$name"}""", 409)
            return post("/api/rooms/${room.id()}/zones", """{"name":"Table"}""", 201).id()
        }

        private fun rule(
            zone: Long,
            title: String,
            minutes: Int,
            priority: Int,
            date: String,
        ): String = """{"zoneId":$zone,"title":"$title","estimatedMinutes":$minutes,"intervalDays":7,"priority":$priority,"startDate":"$date"}"""

        private fun eventually(
            seconds: Long = 45,
            assertion: () -> Unit,
        ) {
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds)
            var last: Throwable? = null
            while (System.nanoTime() < deadline) {
                try {
                    assertion()
                    return
                } catch (error: Exception) {
                    last = error
                } catch (error: AssertionError) {
                    last = error
                }
                Thread.sleep(300)
            }
            throw AssertionError("Condition did not become true in $seconds seconds", last)
        }

        private fun sql(
            database: String,
            sql: String,
        ): String = compose("exec", "-T", "db", "psql", "-U", "postgres", "-d", database, "-Atc", sql).trim()

        private fun producer(): KafkaProducer<String, String> =
            KafkaProducer(
                mapOf<String, Any>(
                    "bootstrap.servers" to "localhost:19094",
                    "key.serializer" to StringSerializer::class.java.name,
                    "value.serializer" to StringSerializer::class.java.name,
                    "max.block.ms" to 5000,
                ),
            )
    }
}
