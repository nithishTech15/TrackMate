package com.example.trackmate

import com.example.trackmate.util.DateTimeUtils
import com.example.trackmate.util.SecurityUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityAndFormattingTest {

    @Test
    fun passwordHashing_verifiesCorrectPasswordAndRejectsWrongPassword() {
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashPassword("Secret123!", salt)

        assertTrue(SecurityUtils.verifyPassword("Secret123!", salt, hash))
        assertFalse(SecurityUtils.verifyPassword("WrongPass!", salt, hash))
        assertNotEquals(hash, SecurityUtils.hashPassword("Secret123!", SecurityUtils.generateSalt()))
    }

    @Test
    fun initials_handlesFullNameSingleNameAndEmail() {
        assertEquals("JD", SecurityUtils.getInitials("John Doe", "john@example.com"))
        assertEquals("AL", SecurityUtils.getInitials("Alice", "alice@example.com"))
        assertEquals("TE", SecurityUtils.getInitials("", "test@example.com"))
    }

    @Test
    fun coordinates_formatWithFiveDecimalPlaces() {
        assertEquals("12.97160, 77.59460", DateTimeUtils.formatCoordinates(12.9716, 77.5946))
    }
}

