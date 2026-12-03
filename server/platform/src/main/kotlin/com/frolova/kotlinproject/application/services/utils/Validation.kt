package com.frolova.kotlinproject.application.services.utils

import com.frolova.kotlinproject.core.exceptions.ValidationException
import java.time.LocalDate
import java.time.format.DateTimeParseException

fun normalizedName(
    value: String,
    field: String,
    maxLength: Int,
): String {
    val normalized = value.trim()

    if (normalized.length > maxLength || normalized.isEmpty()) {
        throw ValidationException("$field: must be from 1 to $maxLength characters")
    }
    return normalized
}

fun positiveId(
    value: Long,
    field: String,
): Long {
    if (value <= 0) {
        throw ValidationException("$field: must be greater than or equal to 0")
    }
    return value
}

fun parseDate(value: String): LocalDate {
    try {
        return LocalDate.parse(value)
    } catch (error: DateTimeParseException) {
        throw ValidationException("date must be like YYYY-MM-DD")
    }
}
