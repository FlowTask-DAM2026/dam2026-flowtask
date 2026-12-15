package pt.uptomar.dam2026.flowtask.data.session

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Cifra simétrica para proteger access e refresh tokens antes de serem gravados no DataStore
 * (ADR-0007, issue #21).
 */
interface SecretCipher {

    fun encrypt(plaintext: String): String

    /** Devolve `null` se o valor estiver corrompido ou se a chave do dispositivo tiver mudado. */
    fun decryptOrNull(encodedCiphertext: String): String?
}

/**
 * Implementação AES-256-GCM autenticada sobre um fornecedor de [SecretKey].
 *
 * O vetor de inicialização (IV) é gerado pela própria cifra em cada escrita (`cipher.iv`), como
 * exige o `AndroidKeyStore`, e guardado junto do criptograma (`[tamanho_iv][iv][dados_e_tag]`) em
 * Base64.
 */
class AesGcmSecretCipher(
    private val keyProvider: () -> SecretKey,
) : SecretCipher {

    override fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keyProvider())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))

        val combined = ByteArray(1 + iv.size + encrypted.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
        return Base64.getEncoder().encodeToString(combined)
    }

    override fun decryptOrNull(encodedCiphertext: String): String? = try {
        val combined = Base64.getDecoder().decode(encodedCiphertext)
        if (combined.size < MIN_PAYLOAD_BYTES) {
            null
        } else {
            val ivLength = combined[0].toInt() and 0xFF
            if (ivLength !in MIN_IV_BYTES..MAX_IV_BYTES || combined.size <= 1 + ivLength) {
                null
            } else {
                val cipher = Cipher.getInstance(TRANSFORMATION)
                val spec = GCMParameterSpec(GCM_TAG_BITS, combined, 1, ivLength)
                cipher.init(Cipher.DECRYPT_MODE, keyProvider(), spec)
                val decrypted = cipher.doFinal(combined, 1 + ivLength, combined.size - 1 - ivLength)
                String(decrypted, StandardCharsets.UTF_8)
            }
        }
    } catch (_: GeneralSecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    companion object {
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val MIN_IV_BYTES = 12
        private const val MAX_IV_BYTES = 16
        private const val MIN_PAYLOAD_BYTES = 1 + MIN_IV_BYTES + (GCM_TAG_BITS / 8)
    }
}

/**
 * Cifra apoiada numa chave AES-256 não exportável do `AndroidKeyStore` (ADR-0007, issue #21).
 */
class AndroidKeystoreSecretCipher(
    private val keyAlias: String = DEFAULT_KEY_ALIAS,
) : SecretCipher by AesGcmSecretCipher({ getOrCreateKeystoreKey(keyAlias) }) {

    companion object {
        const val DEFAULT_KEY_ALIAS = "flowtask_session_aes_key"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"

        @Synchronized
        private fun getOrCreateKeystoreKey(alias: String): SecretKey {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getEntry(alias, null) as? KeyStore.SecretKeyEntry
            if (existing != null) {
                return existing.secretKey
            }

            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            generator.init(spec)
            return generator.generateKey()
        }
    }
}
