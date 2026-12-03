package com.frolova.kotlinproject.core.exceptions

class DependencyUnavailableException(
    message: String,
) : AppException(message)

class DependencyTimeoutException(
    message: String,
) : AppException(message)
