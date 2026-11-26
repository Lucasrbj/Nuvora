package bo.nuvora.app.core.security

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Encrypts and decrypts manual backup archives (.nuvorabak) using PBKDF2WithHmacSHA256
 * and AES-256-GCM authenticated encryption.
 */
object BackupCrypto {

    private val MAGIC_HEADER = "NUVORABAK1".toByteArray(Charsets.UTF_8)
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private const val ITERATIONS = 100_000
    private const val KEY_BITS = 256

    fun encrypt(plaintextUtf8: String, password: String): ByteArray {
        require(password.length >= 6) { "La contraseña de respaldo debe tener al menos 6 caracteres." }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }

        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(MAGIC_HEADER)
        val ciphertext = cipher.doFinal(plaintextUtf8.toByteArray(Charsets.UTF_8))

        val buffer = ByteBuffer.allocate(MAGIC_HEADER.size + SALT_BYTES + IV_BYTES + ciphertext.size)
        buffer.put(MAGIC_HEADER)
        buffer.put(salt)
        buffer.put(iv)
        buffer.put(ciphertext)
        return buffer.array()
    }

    fun decrypt(encryptedBytes: ByteArray, password: String): String {
        val minSize = MAGIC_HEADER.size + SALT_BYTES + IV_BYTES + 16
        require(encryptedBytes.size >= minSize) { "Archivo de respaldo inválido o corrupto." }

        val buffer = ByteBuffer.wrap(encryptedBytes)
        val header = ByteArray(MAGIC_HEADER.size)
        buffer.get(header)
        require(header.contentEquals(MAGIC_HEADER)) { "Formato de respaldo no reconocido por Nuvora." }

        val salt = ByteArray(SALT_BYTES)
        buffer.get(salt)
        val iv = ByteArray(IV_BYTES)
        buffer.get(iv)
        val ciphertext = ByteArray(buffer.remaining())
        buffer.get(ciphertext)

        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(MAGIC_HEADER)
        val plaintext = cipher.doFinal(ciphertext)
        return String(plaintext, Charsets.UTF_8)
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS)
        val secret = factory.generateSecret(spec)
        return SecretKeySpec(secret.encoded, "AES")
    }
}
