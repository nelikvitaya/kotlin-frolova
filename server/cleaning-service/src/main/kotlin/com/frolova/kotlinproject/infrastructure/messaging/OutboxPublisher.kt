package com.frolova.kotlinproject.infrastructure.messaging

import com.frolova.kotlinproject.infrastructure.persistence.Database
import com.frolova.kotlinproject.infrastructure.persistence.execute
import com.frolova.kotlinproject.infrastructure.persistence.long
import com.frolova.kotlinproject.infrastructure.persistence.query
import com.frolova.kotlinproject.infrastructure.persistence.string
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.apache.kafka.clients.producer.KafkaProducer
import org.apache.kafka.clients.producer.ProducerRecord
import org.slf4j.LoggerFactory
import java.util.UUID

class OutboxPublisher(
    private val database: Database,
    private val producer: KafkaProducer<String, String>,
    private val topic: String,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    fun start(scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            while (isActive) {
                try {
                    publishBatch()
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    logger.warn("Outbox is waiting for recovery", error)
                }
                delay(500)
            }
        }
    }

    private suspend fun publishBatch() {
        database.transaction { connection ->
            val events =
                connection.query(
                    """
                    SELECT event_id, task_id, payload FROM outbox
                    WHERE sent_at IS NULL AND available_at <= CURRENT_TIMESTAMP
                    ORDER BY created_at FOR UPDATE SKIP LOCKED LIMIT 10
                    """.trimIndent(),
                ) { row ->
                    OutboxEvent(checkNotNull(row.get("event_id", UUID::class.java)), row.long("task_id"), row.string("payload"))
                }
            for (event in events) {
                try {
                    producer.sendAwait(ProducerRecord(topic, event.taskId.toString(), event.payload))
                    connection.execute("UPDATE outbox SET sent_at = CURRENT_TIMESTAMP, last_error = NULL WHERE event_id = $1", listOf(event.id))
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    connection.execute(
                        """
                        UPDATE outbox SET attempts = attempts + 1, last_error = $1,
                        available_at = CURRENT_TIMESTAMP + make_interval(secs => LEAST(30, attempts + 1))
                        WHERE event_id = $2
                        """.trimIndent(),
                        listOf((error.message ?: "Kafka send failed").take(500), event.id),
                    )
                    logger.warn("Event {} will be retried", event.id)
                }
            }
        }
    }

    private data class OutboxEvent(
        val id: UUID,
        val taskId: Long,
        val payload: String,
    )
}
