package com.example.trackmate.util

import java.security.MessageDigest
import java.security.SecureRandom
import kotlin.math.abs

object SecurityUtils {

    private val AVATAR_PALETTE = listOf(
        "#1A73E8", // Google Blue
        "#D93025", // Google Red
        "#1E8E3E", // Google Green
        "#F29900", // Amber
        "#8E24AA", // Purple
        "#00897B", // Teal
        "#E65100", // Deep Orange
        "#3949AB"  // Indigo
    )

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPassword(password: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$salt:$password".toByteArray(Charsets.UTF_8)
        return digest.digest(input).joinToString("") { "%02x".format(it) }
    }

    fun verifyPassword(password: String, salt: String, expectedHash: String): Boolean {
        val actual = hashPassword(password, salt)
        return MessageDigest.isEqual(
            actual.toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8)
        )
    }

    fun pickAvatarColor(email: String): String {
        val index = abs(email.lowercase().hashCode()) % AVATAR_PALETTE.size
        return AVATAR_PALETTE[index]
    }

    fun getInitials(fullName: String, email: String): String {
        val parts = fullName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            parts.size >= 2 -> "${parts.first().first().uppercaseChar()}${parts.last().first().uppercaseChar()}"
            parts.size == 1 -> parts.first().take(2).uppercase()
            email.isNotBlank() -> email.take(2).uppercase()
            else -> "TM"
        }
    }
}

