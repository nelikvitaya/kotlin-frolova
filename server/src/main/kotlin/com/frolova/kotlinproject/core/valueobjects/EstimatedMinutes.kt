package com.frolova.kotlinproject.core.valueobjects

import com.frolova.kotlinproject.core.exceptions.ValidationException

@JvmInline
value class EstimatedMinutes private constructor(val value: Int)
{
    companion object
    {
        fun of(value: Int) : EstimatedMinutes
        {
            if (value !in 1..240)
            {
                throw ValidationException("value must be between 1 to 240")
            }
            return EstimatedMinutes(value)
        }
    }
}