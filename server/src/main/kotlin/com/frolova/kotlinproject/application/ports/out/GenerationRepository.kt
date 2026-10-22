package com.frolova.kotlinproject.application.ports.out

import java.time.LocalDate

interface GenerationRepository
{
    fun <T> inTransaction(
        date: LocalDate,
        action: (GenerationSessionRepository) -> T
    ): T
}