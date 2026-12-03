package com.frolova.kotlinproject.presentation.mappers

import com.frolova.kotlinproject.core.entities.Room
import com.frolova.kotlinproject.core.entities.Zone
import com.frolova.kotlinproject.presentation.dto.RoomResponse
import com.frolova.kotlinproject.presentation.dto.ZoneResponse

fun Room.toResponse(): RoomResponse = RoomResponse(id, name)

fun Zone.toResponse(): ZoneResponse = ZoneResponse(id, roomId, name)
