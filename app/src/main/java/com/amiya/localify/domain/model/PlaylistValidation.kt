package com.amiya.localify.domain.model

object PlaylistValidation {
    const val MAX_NAME_LENGTH = 100

    sealed class Result {
        data object Valid : Result()
        data class Invalid(val reason: String) : Result()
    }

    fun validateName(raw: String): Result {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return Result.Invalid("Playlist name cannot be blank")
        if (trimmed.length > MAX_NAME_LENGTH) return Result.Invalid("Playlist name too long (max $MAX_NAME_LENGTH)")
        return Result.Valid
    }

    fun sanitizeName(raw: String): String = raw.trim()
}
