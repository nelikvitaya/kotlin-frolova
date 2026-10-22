package com.frolova.kotlinproject.presentation.controllers

import com.frolova.kotlinproject.core.exceptions.ValidationException
import io.ktor.server.application.ApplicationCall

internal fun ApplicationCall.longParameter(name: String): Long
{
    val textValue: String? = parameters[name]

    if (textValue == null)
    {
        throw ValidationException("$name must be number")
    }

    val number: Long? = textValue.toLongOrNull()

    if (number == null)
    {
        throw ValidationException("$name must be number")
    }

    return number
}