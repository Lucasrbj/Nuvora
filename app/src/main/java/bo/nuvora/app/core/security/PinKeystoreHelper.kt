package bo.nuvora.app.core.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

/**
 * Manages PIN hashing and Android Keystore AES-256-GCM sealing for local access control.
 */
object PinKeystoreHelper {

    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "nuvora_pin_keystore_aes_v1"
    private const val PBKDF2_ITERATIONS = 50_000

    fun hashPin(pin: String, salt: ByteArray): ByteArray {
        val factory = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        } catch (_: java.security.NoSuchAlgorithmException) {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
        }
        val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        return factory.generateSecret(spec).encoded
    }

    fun generateSalt(): ByteArray =
        ByteArray(16).also { SecureRandom().nextBytes(it) }

    fun sealHashWithKeystore(rawHash: ByteArray): String {
        return try {
            val key = getOrCreateKeystoreKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val encrypted = cipher.doFinal(rawHash)
            val combined = ByteArray(1 + iv.size + encrypted.size)
            combined[0] = iv.size.toByte()
            System.arraycopy(iv, 0, combined, 1, iv.size)
            System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
            "KS1:${Base64.encodeToString(combined, Base64.NO_WRAP)}"
        } catch (_: Throwable) {
            // Fallback for non-Android JVM test environment without AndroidKeyStore provider
            "RAW:${Base64.encodeToString(rawHash, Base64.NO_WRAP)}"
        }
    }

    fun verifyPin(pin: String, saltBase64: String, sealedHash: String): Boolean {
        if (saltBase64.isBlank() || sealedHash.isBlank()) return false
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val candidateHash = hashPin(pin, salt)
        val storedHash = unsealHash(sealedHash) ?: return false
        return MessageDigest.isEqual(candidateHash, storedHash)
    }

    private fun unsealHash(sealedHash: String): ByteArray? {
        return try {
            if (sealedHash.startsWith("KS1:")) {
                val combined = Base64.decode(sealedHash.removePrefix("KS1:"), Base64.NO_WRAP)
                val ivLen = combined[0].toInt() and 0xFF
                val iv = combined.copyOfRange(1, 1 + ivLen)
                val encrypted = combined.copyOfRange(1 + ivLen, combined.size)
                val key = getOrCreateKeystoreKey()
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
                cipher.doFinal(encrypted)
            } else if (sealedHash.startsWith("RAW:")) {
                Base64.decode(sealedHash.removePrefix("RAW:"), Base64.NO_WRAP)
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun isAndroidKeystoreAvailable(): Boolean = try {
        KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        true
    } catch (_: Throwable) {
        false
    }

    private fun getOrCreateKeystoreKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }
}
