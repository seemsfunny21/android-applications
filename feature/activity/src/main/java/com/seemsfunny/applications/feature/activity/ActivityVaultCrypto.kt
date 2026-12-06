package com.seemsfunny.applications.feature.activity

import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal object ActivityVaultCrypto {
    private const val FORMAT = "activity-vault-v1"
    private const val ITERATIONS = 600_000
    private val aad = "activity-vault-v1".toByteArray(StandardCharsets.UTF_8)
    private val random = SecureRandom()

    fun seal(plainText: String, password: String): String {
        require(password.length >= 12) { "Χρειάζεται συνθηματικό τουλάχιστον 12 χαρακτήρων." }
        val plainBytes = plainText.toByteArray(StandardCharsets.UTF_8)
        require(plainBytes.size <= 20 * 1024 * 1024) { "Το ιστορικό υπερβαίνει το όριο του κρυπτογραφημένου backup." }
        val salt = ByteArray(16).also(random::nextBytes)
        val iv = ByteArray(12).also(random::nextBytes)
        val key = derive(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        cipher.updateAAD(aad)
        val encrypted = cipher.doFinal(plainBytes)
        return JSONObject()
            .put("format", FORMAT)
            .put("salt", salt.toHex())
            .put("iv", iv.toHex())
            .put("ciphertext", encrypted.toHex())
            .toString()
    }

    fun open(encryptedText: String, password: String): String {
        require(password.length >= 12) { "Χρειάζεται συνθηματικό τουλάχιστον 12 χαρακτήρων." }
        val root = JSONObject(encryptedText)
        require(root.optString("format") == FORMAT) { "Μη έγκυρο κρυπτογραφημένο αντίγραφο." }
        val salt = root.optString("salt").hexToBytes(16)
        val iv = root.optString("iv").hexToBytes(12)
        val cipherText = root.optString("ciphertext").hexToBytes()
        require(cipherText.size >= 16 && cipherText.size <= 20 * 1024 * 1024) { "Μη έγκυρο μέγεθος κρυπτογραφημένου αρχείου." }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, derive(password, salt), GCMParameterSpec(128, iv))
        cipher.updateAAD(aad)
        return try {
            String(cipher.doFinal(cipherText), StandardCharsets.UTF_8)
        } catch (_: Exception) {
            throw IllegalArgumentException("Λάθος συνθηματικό ή κατεστραμμένο αντίγραφο.")
        }
    }

    private fun derive(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256)
        return try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            SecretKeySpec(bytes, "AES")
        } finally { spec.clearPassword() }
    }

    private fun ByteArray.toHex(): String = joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }

    private fun String.hexToBytes(expectedSize: Int? = null): ByteArray {
        require(length % 2 == 0 && matches(Regex("^[a-fA-F0-9]*$"))) { "Μη έγκυρο κρυπτογραφημένο αρχείο." }
        if (expectedSize != null) require(length == expectedSize * 2) { "Μη έγκυρο κρυπτογραφημένο αρχείο." }
        return chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    }
}
