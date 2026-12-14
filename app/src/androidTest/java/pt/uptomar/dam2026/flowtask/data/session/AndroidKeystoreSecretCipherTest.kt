package pt.uptomar.dam2026.flowtask.data.session

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** Issue 2.7 (#21): cifra e decifra tokens usando uma chave real do `AndroidKeyStore`. */
@RunWith(AndroidJUnit4::class)
class AndroidKeystoreSecretCipherTest {

    @Test
    fun encryptsWithRandomizedIvAndDecryptsUsingAndroidKeystore() {
        val cipher = AndroidKeystoreSecretCipher(keyAlias = "flowtask_test_session_key")
        val secret = "eyJhbGciOiJIUzI1NiJ9.token-de-teste"

        val firstCiphertext = cipher.encrypt(secret)
        val secondCiphertext = cipher.encrypt(secret)

        assertNotEquals(secret, firstCiphertext)
        assertNotEquals(firstCiphertext, secondCiphertext)
        assertEquals(secret, cipher.decryptOrNull(firstCiphertext))
        assertEquals(secret, cipher.decryptOrNull(secondCiphertext))
        assertNull(cipher.decryptOrNull("texto-corrompido-invalido"))
    }
}
