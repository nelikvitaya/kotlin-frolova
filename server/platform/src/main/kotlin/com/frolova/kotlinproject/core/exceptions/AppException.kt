package com.frolova.kotlinproject.core.exceptions

sealed class AppException(
    message: String,
) : RuntimeException(message)
