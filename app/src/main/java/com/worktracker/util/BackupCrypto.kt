package com.worktracker.util

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Optional password-based encryption for backup exports, so a file exported to shared or cloud
 * storage isn't readable by anyone who gets hold of it without also knowing the password.
 * AES-256-GCM with a PBKDF2-derived key. Nothing here ever leaves the device — nor is the
 * password itself stored anywhere.
 */
object BackupCrypto {
    private const val MAGIC = "WTTENC1"
    private const val ITERATIONS = 120_000
    private const val KEY_LEN_BITS = 256
    private const val GCM_TAG_BITS = 128
    private const val SALT_LEN = 16
    private const val IV_LEN = 12

    fun isEncrypted(content: String): Boolean = content.startsWith(MAGIC)

    fun encrypt(plaintext: String, password: String): String {
        val salt = ByteArray(SALT_LEN).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val payload = salt + iv + ciphertext
        return MAGIC + "\n" + Base64.getEncoder().encodeToString(payload)
    }

    /** @throws Exception if the password is wrong or the content is corrupt/truncated. */
    fun decrypt(content: String, password: String): String {
        val body = content.removePrefix(MAGIC).trimStart('\n', '\r')
        val payload = Base64.getDecoder().decode(body)
        require(payload.size > SALT_LEN + IV_LEN) { "Corrupt backup file" }
        val salt = payload.copyOfRange(0, SALT_LEN)
        val iv = payload.copyOfRange(SALT_LEN, SALT_LEN + IV_LEN)
        val ciphertext = payload.copyOfRange(SALT_LEN + IV_LEN, payload.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LEN_BITS)
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }
}
