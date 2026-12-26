package pt.uptomar.dam2026.flowtask.data.session

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import java.io.IOException
import java.nio.charset.StandardCharsets
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Issue 2.7 (#21): verifica que a `SessionStore` encripta os tokens em disco, mantém a sessão ao
 * fechar e reabrir a app, guarda o último board usado e limpa tudo no logout.
 */
class SessionStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `closing and reopening the store preserves session while keeping tokens encrypted on disk`() = runBlocking {
        val file = File(tempFolder.newFolder(), "session.preferences_pb")
        val key = generateAes256Key()
        val cipher = AesGcmSecretCipher { key }

        val initialSession = StoredSession(
            userId = 7L,
            email = "ana@example.pt",
            accessToken = "jwt-super-secreto-acesso",
            refreshToken = "token-super-secreto-refresh",
        )

        withStore(file, cipher) { firstInstance ->
            assertFalse(firstInstance.isAuthenticatedFlow.first())
            firstInstance.saveSession(initialSession)
            firstInstance.setLastUsedBoardId(12L)
            assertTrue(firstInstance.isAuthenticatedFlow.first())
        }

        // O ficheiro gravado em disco nunca pode conter os tokens em texto limpo.
        val rawDiskText = file.readBytes().toString(StandardCharsets.ISO_8859_1)
        assertFalse(rawDiskText.contains("jwt-super-secreto-acesso"))
        assertFalse(rawDiskText.contains("token-super-secreto-refresh"))

        // Reabrir uma nova instância sobre o mesmo ficheiro simula fechar e voltar a abrir a app.
        withStore(file, cipher) { reopenedInstance ->
            assertTrue(reopenedInstance.isAuthenticatedFlow.first())
            assertEquals(initialSession, reopenedInstance.currentSession())
            assertEquals(12L, reopenedInstance.lastUsedBoardIdFlow.first())
        }
    }

    @Test
    fun `updateTokens rotates encrypted tokens while keeping user identity`() = runBlocking {
        val file = File(tempFolder.newFolder(), "rotate.preferences_pb")
        val key = generateAes256Key()
        val cipher = AesGcmSecretCipher { key }

        withStore(file, cipher) { store ->
            store.saveSession(
                StoredSession(
                    userId = 3L,
                    email = "rui@example.pt",
                    accessToken = "antigo-access",
                    refreshToken = "antigo-refresh",
                ),
            )
            store.updateTokens(accessToken = "novo-access", refreshToken = "novo-refresh")

            assertEquals(
                StoredSession(3L, "rui@example.pt", "novo-access", "novo-refresh"),
                store.currentSession(),
            )
        }
    }

    @Test
    fun `logout revokes refresh token remotely, wipes stored tokens and clears local cache even when offline`() =
        runBlocking {
            val file = File(tempFolder.newFolder(), "logout.preferences_pb")
            val key = generateAes256Key()
            val cipher = AesGcmSecretCipher { key }

            var revokedToken: String? = null
            var localCacheCleared = 0

            withStore(file, cipher) { store ->
                store.saveSession(
                    StoredSession(1L, "ana@example.pt", "access-1", "refresh-1"),
                )
                store.setLastUsedBoardId(99L)

                store.logout(
                    revokeRemote = { token ->
                        revokedToken = token
                        throw IOException("Sem ligação durante o logout")
                    },
                    clearLocalCache = { localCacheCleared++ },
                )

                assertEquals("refresh-1", revokedToken)
                assertEquals(1, localCacheCleared)
                assertFalse(store.isAuthenticatedFlow.first())
                assertNull(store.currentSession())
                assertNull(store.lastUsedBoardIdFlow.first())
            }
        }

    @Test
    fun `unreadable ciphertext from a different key degrades cleanly to logged-out state`() = runBlocking {
        val file = File(tempFolder.newFolder(), "rotated-key.preferences_pb")
        val oldKeyCipher = AesGcmSecretCipher { generateAes256Key() }
        val newKeyCipher = AesGcmSecretCipher { generateAes256Key() }

        withStore(file, oldKeyCipher) { store ->
            store.saveSession(StoredSession(1L, "ana@example.pt", "access", "refresh"))
        }

        withStore(file, newKeyCipher) { storeWithDifferentKey ->
            assertFalse(storeWithDifferentKey.isAuthenticatedFlow.first())
            assertNull(storeWithDifferentKey.currentSession())
        }
    }

    private suspend fun withStore(
        file: File,
        cipher: SecretCipher,
        block: suspend (SessionStore) -> Unit,
    ) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val dataStore = PreferenceDataStoreFactory.create(scope = scope) { file }
            block(SessionStore(dataStore, cipher))
        } finally {
            scope.cancel()
        }
    }

    private fun generateAes256Key(): SecretKey =
        KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
}
