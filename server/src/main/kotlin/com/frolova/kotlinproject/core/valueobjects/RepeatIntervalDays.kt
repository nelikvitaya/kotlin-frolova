package com.frolova.kotlinproject.core.valueobjects

import com.frolova.kotlinproject.core.exceptions.ValidationException

@JvmInline
value class RepeatIntervalDays private constructor(val value: Int)
{
    companion object
    {
        fun of(value: Int): RepeatIntervalDays
        {
            if (value !in 1..365)
            {
                throw ValidationException("value must be between 1 and 365")
            }
            return RepeatIntervalDays(value)
        }
    }
}