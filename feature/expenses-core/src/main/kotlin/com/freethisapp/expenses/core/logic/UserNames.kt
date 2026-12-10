package com.freethisapp.expenses.core.logic

object UserNames {
    private val pattern = Regex("^[a-z0-9][a-z0-9._]{2,19}$")

    /** Lower-cases and trims, so "Akanksha " and "akanksha" are the same user. */
    fun normalize(raw: String): String = raw.trim().lowercase()

    /** Null when valid, otherwise a short reason to show under the field. */
    fun problem(raw: String): String? {
        val name = normalize(raw)
        return when {
            name.length < 3 -> "At least 3 characters"
            name.length > 20 -> "At most 20 characters"
            !pattern.matches(name) -> "Use letters, numbers, dots or underscores"
            else -> null
        }
    }
}
