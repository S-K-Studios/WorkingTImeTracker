package com.worktracker.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCryptoTest {

    @Test
    fun encryptThenDecrypt_roundTrips() {
        val plaintext = """{"backupVersion":2,"jobs":[{"name":"Cafe"}]}"""
        val encrypted = BackupCrypto.encrypt(plaintext, "correct horse battery staple")
        assertTrue(BackupCrypto.isEncrypted(encrypted))
        assertEquals(plaintext, BackupCrypto.decrypt(encrypted, "correct horse battery staple"))
    }

    @Test
    fun plainJson_isNotDetectedAsEncrypted() {
        assertFalse(BackupCrypto.isEncrypted("""{"backupVersion":2}"""))
    }

    @Test
    fun wrongPassword_failsToDecrypt() {
        val encrypted = BackupCrypto.encrypt("secret data", "correct password")
        assertThrows(Exception::class.java) {
            BackupCrypto.decrypt(encrypted, "wrong password")
        }
    }

    @Test
    fun sameInput_producesDifferentCiphertextEachTime() {
        // Random salt/iv per call, even for identical plaintext+password.
        val a = BackupCrypto.encrypt("same text", "same password")
        val b = BackupCrypto.encrypt("same text", "same password")
        assertFalse(a == b)
    }
}
