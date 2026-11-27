package com.worktracker.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionRequestsTest {

    @Test
    fun fallbackCodeIsWithinLower16Bits() {
        assertTrue(PermissionRequests.isValidRequestCode(PermissionRequests.NOTIFICATION_REQUEST_CODE))
        assertFalse(PermissionRequests.isValidRequestCode(0x10000)) // what the registry hands out: the crash
    }

    @Test
    fun alreadyGrantedDoesNotLaunch() {
        var launched = false
        val issued = PermissionRequests.requestIfNeeded(34, { true }, { launched = true }, {})
        assertFalse(issued); assertFalse(launched)
    }

    @Test
    fun preAndroid13NeedsNoRequest() {
        var launched = false
        assertFalse(PermissionRequests.requestIfNeeded(32, { false }, { launched = true }, {}))
        assertFalse(launched)
    }

    @Test
    fun launcherCrashWith16BitErrorFallsBackInsteadOfCrashing() {
        var fallback = 0
        val errors = mutableListOf<Throwable>()
        val issued = PermissionRequests.requestIfNeeded(
            34, { false },
            { throw IllegalArgumentException("Can only use lower 16 bits for requestCode") },
            { fallback++ }, { errors += it }
        )
        assertTrue(issued); assertEquals(1, fallback); assertEquals(1, errors.size)
    }

    @Test
    fun bothPathsFailingNeverThrows() {
        val issued = PermissionRequests.requestIfNeeded(
            34, { false }, { error("a") }, { error("b") }
        )
        assertFalse(issued)
    }

    @Test
    fun grantCheckFailureNeverThrows() {
        assertFalse(PermissionRequests.requestIfNeeded(34, { error("x") }, {}, {}))
    }
}
