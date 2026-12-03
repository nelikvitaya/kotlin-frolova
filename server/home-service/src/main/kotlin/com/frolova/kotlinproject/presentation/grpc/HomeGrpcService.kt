package com.frolova.kotlinproject.presentation.grpc

import com.frolova.kotlinproject.application.services.PlanService
import com.frolova.kotlinproject.contracts.home.GetZoneRequest
import com.frolova.kotlinproject.contracts.home.HomeCatalogGrpcKt
import com.frolova.kotlinproject.contracts.home.ZoneReply
import com.frolova.kotlinproject.core.exceptions.NotFoundException
import com.frolova.kotlinproject.core.exceptions.ValidationException
import io.grpc.Status
import kotlinx.coroutines.CancellationException
import org.slf4j.LoggerFactory

class HomeGrpcService(
    private val plan: PlanService,
) : HomeCatalogGrpcKt.HomeCatalogCoroutineImplBase() {
    override suspend fun getZone(request: GetZoneRequest): ZoneReply {
        try {
            val zone = plan.requireZone(request.id)
            return ZoneReply
                .newBuilder()
                .setId(zone.id)
                .setRoomId(zone.roomId)
                .setName(zone.name)
                .build()
        } catch (error: CancellationException) {
            throw error
        } catch (error: NotFoundException) {
            throw Status.NOT_FOUND.withDescription(error.message).asRuntimeException()
        } catch (error: ValidationException) {
            throw Status.INVALID_ARGUMENT.withDescription(error.message).asRuntimeException()
        } catch (error: Exception) {
            LoggerFactory.getLogger(javaClass).error("Zone lookup failed", error)
            throw Status.UNAVAILABLE.withDescription("Home database is unavailable").asRuntimeException()
        }
    }
}
