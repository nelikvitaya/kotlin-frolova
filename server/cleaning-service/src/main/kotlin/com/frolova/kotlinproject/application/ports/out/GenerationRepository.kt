package com.frolova.kotlinproject.application.ports.out

import java.time.LocalDate

interface GenerationRepository {
    suspend fun <T> inTransaction(
        date: LocalDate,
        action: suspend (GenerationSessionRepository) -> T,
    ): T
}
