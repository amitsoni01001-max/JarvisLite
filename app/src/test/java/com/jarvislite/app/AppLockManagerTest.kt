package com.jarvislite.app

import com.jarvislite.app.model.AllowedPasscodeUser
import com.jarvislite.app.security.AppLockManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockManagerTest {

    @Test
    fun validatesNumericPinLength() {
        assertTrue(AppLockManager.isValidPasscode("1234"))
        assertTrue(AppLockManager.isValidPasscode("12345678"))
        assertFalse(AppLockManager.isValidPasscode("123"))
        assertFalse(AppLockManager.isValidPasscode("123456789"))
        assertFalse(AppLockManager.isValidPasscode("12ab"))
    }

    @Test
    fun saltedSha256ProducesDistinctHashesAndVerifiesConstantly() {
        val h1 = AppLockManager.hashPasscode("2580")
        val h2 = AppLockManager.hashPasscode("2580")
        assertNotEquals("Each salt must yield a distinct hash", h1, h2)
        assertTrue(AppLockManager.verifyPasscode("2580", h1))
        assertTrue(AppLockManager.verifyPasscode("2580", h2))
        assertFalse(AppLockManager.verifyPasscode("2581", h1))
        assertFalse(AppLockManager.verifyPasscode("2580", "badhash"))
    }

    @Test
    fun matchesOwnerAndAllowedGuestsWhileIgnoringDisabledUsers() {
        val owner = AllowedPasscodeUser("owner", "Amit", isOwner = true, AppLockManager.hashPasscode("1122"), enabled = true)
        val brother = AllowedPasscodeUser("bro", "Brother", isOwner = false, AppLockManager.hashPasscode("4455"), enabled = true)
        val paused = AllowedPasscodeUser("old", "Guest", isOwner = false, AppLockManager.hashPasscode("9988"), enabled = false)
        val users = listOf(owner, brother, paused)

        val matchedOwner = AppLockManager.matchPasscodeUser("1122", users)
        assertNotNull(matchedOwner)
        assertEquals("Amit", matchedOwner!!.name)
        assertTrue(matchedOwner.isOwner)

        val matchedGuest = AppLockManager.matchPasscodeUser("4455", users)
        assertNotNull(matchedGuest)
        assertEquals("Brother", matchedGuest!!.name)
        assertFalse(matchedGuest.isOwner)

        assertNull(AppLockManager.matchPasscodeUser("9988", users))
        assertNull(AppLockManager.matchPasscodeUser("0000", users))

        assertTrue(AppLockManager.verifyOwnerPasscode("1122", users))
        assertFalse(AppLockManager.verifyOwnerPasscode("4455", users))
        assertTrue(AppLockManager.hasAnyActiveCredentials(users, fingerprintEnabled = false))
        assertFalse(AppLockManager.hasAnyActiveCredentials(listOf(paused), fingerprintEnabled = false))
    }
}
