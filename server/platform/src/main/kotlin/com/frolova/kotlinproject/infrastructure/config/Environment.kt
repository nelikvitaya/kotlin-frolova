package com.frolova.kotlinproject.infrastructure.config

fun requiredEnvironment(name: String): String = System.getenv(name)?.takeIf { it.isNotBlank() } ?: error("Set $name")

fun environmentInt(
    name: String,
    default: Int,
): Int {
    val value = System.getenv(name) ?: return default
    return value.toIntOrNull()?.takeIf { it > 0 } ?: error("$name must be a positive integer")
}
