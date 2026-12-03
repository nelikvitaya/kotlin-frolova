package com.frolova.kotlinproject.infrastructure.persistence.mappers

import com.frolova.kotlinproject.core.entities.Room
import com.frolova.kotlinproject.core.entities.Zone
import com.frolova.kotlinproject.infrastructure.persistence.long
import com.frolova.kotlinproject.infrastructure.persistence.string
import io.r2dbc.spi.Row

fun Row.toRoom(): Room = Room(long("id"), string("name"))

fun Row.toZone(): Zone = Zone(long("id"), long("room_id"), string("name"))
