package com.frolova.kotlinproject.presentation.dto

import kotlinx.serialization.Serializable

@Serializable
data class NameRequest(
    val name: String,
)

@Serializable
data class RoomResponse(
    val id: Long,
    val name: String,
)

@Serializable
data class ZoneResponse(
    val id: Long,
    val roomId: Long,
    val name: String,
)
