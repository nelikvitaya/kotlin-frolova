package com.frolova.kotlinproject.core.valueobjects

import com.frolova.kotlinproject.core.exceptions.ValidationException

@JvmInline
value class CleaningPriority private constructor (val value: Int)
{
    companion object
    {
        fun of(value: Int) : CleaningPriority
        {
            if (value !in 1..5)
            {
                throw ValidationException("value must be between 1 to 5")
            }
            return CleaningPriority(value)
        }
    }
}