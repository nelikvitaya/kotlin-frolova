package com.frolova.kotlinproject.infrastructure.grpc

import com.frolova.kotlinproject.application.ports.out.ZoneCatalogPort
import com.frolova.kotlinproject.contracts.home.GetZoneRequest
import com.frolova.kotlinproject.contracts.home.HomeCatalogGrpcKt
import com.frolova.kotlinproject.core.exceptions.DependencyTimeoutException
import com.frolova.kotlinproject.core.exceptions.DependencyUnavailableException
import com.frolova.kotlinproject.core.exceptions.NotFoundException
import com.frolova.kotlinproject.core.exceptions.ValidationException
import io.grpc.Status
import io.grpc.StatusException
import io.grpc.StatusRuntimeException
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

class GrpcZoneCatalogClient(
    private val stub: HomeCatalogGrpcKt.HomeCatalogCoroutineStub,
    private val timeoutMillis: Long = 1200,
    private val attempts: Int = 2,
) : ZoneCatalogPort {
    override suspend fun requireZone(zoneId: Long) {
        val request = GetZoneRequest.newBuilder().setId(zoneId).build()
        repeat(attempts) { attempt ->
            try {
                stub.withDeadlineAfter(timeoutMillis, TimeUnit.MILLISECONDS).getZone(request)
                return
            } catch (error: StatusException) {
                if (!handle(error.status, zoneId, attempt)) throw error
            } catch (error: StatusRuntimeException) {
                if (!handle(error.status, zoneId, attempt)) throw error
            }
            delay(100L * (attempt + 1))
        }
    }

    private fun handle(
        status: Status,
        zoneId: Long,
        attempt: Int,
    ): Boolean {
        when (status.code) {
            Status.Code.NOT_FOUND -> throw NotFoundException("Zone $zoneId not found")
            Status.Code.INVALID_ARGUMENT -> throw ValidationException("Invalid zoneId")
            Status.Code.DEADLINE_EXCEEDED -> throw DependencyTimeoutException("Home service did not respond in time")
            Status.Code.UNAVAILABLE ->
                if (attempt + 1 >= attempts) {
                    throw DependencyUnavailableException("Home service is unavailable")
                }
            else -> throw DependencyUnavailableException("Home service request failed")
        }
        return true
    }
}
