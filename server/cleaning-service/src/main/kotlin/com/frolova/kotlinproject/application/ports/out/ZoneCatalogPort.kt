package com.frolova.kotlinproject.application.ports.out

interface ZoneCatalogPort {
    suspend fun requireZone(zoneId: Long)
}
