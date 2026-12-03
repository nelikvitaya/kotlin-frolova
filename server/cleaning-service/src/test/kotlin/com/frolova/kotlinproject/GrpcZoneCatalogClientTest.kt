package com.frolova.kotlinproject

import com.frolova.kotlinproject.contracts.home.GetZoneRequest
import com.frolova.kotlinproject.contracts.home.HomeCatalogGrpcKt
import com.frolova.kotlinproject.contracts.home.ZoneReply
import com.frolova.kotlinproject.core.exceptions.DependencyTimeoutException
import com.frolova.kotlinproject.core.exceptions.DependencyUnavailableException
import com.frolova.kotlinproject.core.exceptions.NotFoundException
import com.frolova.kotlinproject.infrastructure.grpc.GrpcZoneCatalogClient
import io.grpc.ManagedChannelBuilder
import io.grpc.Status
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GrpcZoneCatalogClientTest {
    @Test
    fun `temporary unavailable response is retried and then succeeds`() =
        runBlocking {
            val calls = AtomicInteger()
            val service =
                object : HomeCatalogGrpcKt.HomeCatalogCoroutineImplBase() {
                    override suspend fun getZone(request: GetZoneRequest): ZoneReply {
                        if (calls.incrementAndGet() == 1) throw Status.UNAVAILABLE.asRuntimeException()
                        return ZoneReply.newBuilder().setId(request.id).build()
                    }
                }
            withClient(service) { client -> client.requireZone(1) }
            assertEquals(2, calls.get())
        }

    @Test
    fun `not found is not retried`() =
        runBlocking {
            val calls = AtomicInteger()
            val service =
                object : HomeCatalogGrpcKt.HomeCatalogCoroutineImplBase() {
                    override suspend fun getZone(request: GetZoneRequest): ZoneReply {
                        calls.incrementAndGet()
                        throw Status.NOT_FOUND.asRuntimeException()
                    }
                }
            withClient(service) { client -> assertFailsWith<NotFoundException> { client.requireZone(999) } }
            assertEquals(1, calls.get())
        }

    @Test
    fun `slow service returns a bounded timeout`() =
        runBlocking {
            val service =
                object : HomeCatalogGrpcKt.HomeCatalogCoroutineImplBase() {
                    override suspend fun getZone(request: GetZoneRequest): ZoneReply {
                        delay(5000)
                        return ZoneReply.getDefaultInstance()
                    }
                }
            withClient(service, 50) { client -> assertFailsWith<DependencyTimeoutException> { client.requireZone(1) } }
        }

    @Test
    fun `unavailable service stops after configured attempts`() =
        runBlocking {
            val calls = AtomicInteger()
            val service =
                object : HomeCatalogGrpcKt.HomeCatalogCoroutineImplBase() {
                    override suspend fun getZone(request: GetZoneRequest): ZoneReply {
                        calls.incrementAndGet()
                        throw Status.UNAVAILABLE.asRuntimeException()
                    }
                }
            withClient(service) { client -> assertFailsWith<DependencyUnavailableException> { client.requireZone(1) } }
            assertEquals(2, calls.get())
        }

    private suspend fun withClient(
        service: HomeCatalogGrpcKt.HomeCatalogCoroutineImplBase,
        timeout: Long = 10000,
        action: suspend (GrpcZoneCatalogClient) -> Unit,
    ) {
        val server =
            NettyServerBuilder
                .forPort(0)
                .addService(service)
                .build()
                .start()
        val channel =
            ManagedChannelBuilder
                .forAddress("localhost", server.port)
                .usePlaintext()
                .disableRetry()
                .build()
        try {
            action(GrpcZoneCatalogClient(HomeCatalogGrpcKt.HomeCatalogCoroutineStub(channel), timeout, 2))
        } finally {
            channel.shutdownNow().awaitTermination(3, TimeUnit.SECONDS)
            server.shutdownNow().awaitTermination(3, TimeUnit.SECONDS)
        }
    }
}
