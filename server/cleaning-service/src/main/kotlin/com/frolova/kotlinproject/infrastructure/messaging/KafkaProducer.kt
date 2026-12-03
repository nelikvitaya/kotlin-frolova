package com.frolova.kotlinproject.infrastructure.messaging

import com.frolova.kotlinproject.infrastructure.config.requiredEnvironment
import kotlinx.coroutines.suspendCancellableCoroutine
import org.apache.kafka.clients.producer.KafkaProducer
import org.apache.kafka.clients.producer.ProducerRecord
import org.apache.kafka.common.serialization.StringSerializer
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

fun createProducer(clientId: String): KafkaProducer<String, String> =
    KafkaProducer(
        mapOf<String, Any>(
            "bootstrap.servers" to requiredEnvironment("KAFKA_BOOTSTRAP_SERVERS"),
            "client.id" to clientId,
            "key.serializer" to StringSerializer::class.java.name,
            "value.serializer" to StringSerializer::class.java.name,
            "enable.idempotence" to true,
            "acks" to "all",
            "request.timeout.ms" to 1500,
            "delivery.timeout.ms" to 4000,
            "max.block.ms" to 1500,
            "retries" to 3,
        ),
    )

suspend fun KafkaProducer<String, String>.sendAwait(record: ProducerRecord<String, String>) {
    suspendCancellableCoroutine<Unit> { continuation ->
        val future =
            send(record) { _, error ->
                if (error == null) continuation.resume(Unit) else continuation.resumeWithException(error)
            }
        continuation.invokeOnCancellation { future.cancel(false) }
    }
}
