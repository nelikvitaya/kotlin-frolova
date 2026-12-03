package com.frolova.kotlinproject.infrastructure.messaging

import com.frolova.kotlinproject.application.services.HistoryService
import com.frolova.kotlinproject.contracts.events.TaskCompleted
import com.frolova.kotlinproject.core.exceptions.ValidationException
import com.frolova.kotlinproject.infrastructure.config.requiredEnvironment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.apache.kafka.clients.consumer.KafkaConsumer
import org.apache.kafka.clients.consumer.OffsetAndMetadata
import org.apache.kafka.clients.producer.KafkaProducer
import org.apache.kafka.clients.producer.ProducerRecord
import org.apache.kafka.common.TopicPartition
import org.apache.kafka.common.serialization.StringDeserializer
import org.slf4j.LoggerFactory
import java.time.Duration

class HistoryConsumer(
    private val service: HistoryService,
    private val producer: KafkaProducer<String, String>,
    private val topic: String,
    private val deadLetterTopic: String,
) {
    private val logger = LoggerFactory.getLogger(javaClass)
    private val json = Json { ignoreUnknownKeys = true }

    fun start(scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            val consumer =
                KafkaConsumer<String, String>(
                    mapOf<String, Any>(
                        "bootstrap.servers" to requiredEnvironment("KAFKA_BOOTSTRAP_SERVERS"),
                        "group.id" to "cleaning-history-v1",
                        "key.deserializer" to StringDeserializer::class.java.name,
                        "value.deserializer" to StringDeserializer::class.java.name,
                        "enable.auto.commit" to false,
                        "auto.offset.reset" to "earliest",
                        "max.poll.records" to 1,
                        "default.api.timeout.ms" to 3000,
                    ),
                )
            try {
                consumer.subscribe(listOf(topic))
                while (isActive) {
                    try {
                        val records = consumer.poll(Duration.ofMillis(500))
                        for (record in records) {
                            val partition = TopicPartition(record.topic(), record.partition())
                            try {
                                try {
                                    service.record(json.decodeFromString<TaskCompleted>(record.value()))
                                } catch (error: SerializationException) {
                                    producer.sendAwait(ProducerRecord(deadLetterTopic, record.key(), record.value()))
                                    logger.warn("Invalid JSON event moved to dead letter topic")
                                } catch (error: ValidationException) {
                                    producer.sendAwait(ProducerRecord(deadLetterTopic, record.key(), record.value()))
                                    logger.warn("Invalid event moved to dead letter topic: {}", error.message)
                                }
                                consumer.commitSync(mapOf(partition to OffsetAndMetadata(record.offset() + 1)), Duration.ofSeconds(3))
                            } catch (error: CancellationException) {
                                throw error
                            } catch (error: Exception) {
                                consumer.seek(partition, record.offset())
                                logger.warn("Event processing will be retried", error)
                                delay(1000)
                            }
                        }
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        logger.warn("Kafka consumer is waiting for recovery", error)
                        delay(1000)
                    }
                }
            } finally {
                consumer.close(Duration.ofSeconds(3))
            }
        }
    }
}
