package pt.uptomar.dam2026.flowtask.data.session

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Dados da sessão autenticada guardados localmente (ADR-0007, issue #21).
 */
data class StoredSession(
    val userId: Long,
    val email: String,
    val accessToken: String,
    val refreshToken: String,
)

/**
 * Armazenamento persistente da sessão e de preferências do utilizador com Jetpack DataStore e
 * encriptação AES-GCM através do Android Keystore (ADR-0007, ADR-0008, ADR-0012, issue #21).
 *
 * - Os tokens (`accessToken` e `refreshToken`) são cifrados antes de irem para disco.
 * - Guarda também o identificador do último board usado ([lastUsedBoardIdFlow]), para pré-selecionar
 *   o destino no fluxo de voz (ADR-0012).
 * - O [logout] tenta revogar o refresh token no backend, apaga sempre os tokens locais e limpa a
 *   cache Room mesmo que o dispositivo esteja sem rede.
 */
class SessionStore(
    private val dataStore: DataStore<Preferences>,
    private val cipher: SecretCipher,
) {

    private val safePreferences: Flow<Preferences> = dataStore.data.catch { ex ->
        if (ex is IOException) {
            emit(emptyPreferences())
        } else {
            throw ex
        }
    }

    /** Sessão atual; emite `null` quando não há sessão ou depois do logout. */
    val sessionFlow: Flow<StoredSession?> = safePreferences
        .map { prefs -> prefs.readDecryptedSession() }
        .distinctUntilChanged()

    /** Indica se existe sessão válida guardada para decidir entre os ecrãs de Login e de Boards. */
    val isAuthenticatedFlow: Flow<Boolean> = sessionFlow
        .map { it != null }
        .distinctUntilChanged()

    /** Último board Kanban escolhido pelo utilizador (ADR-0012). */
    val lastUsedBoardIdFlow: Flow<Long?> = safePreferences
        .map { prefs -> prefs[KEY_LAST_USED_BOARD_ID] }
        .distinctUntilChanged()

    suspend fun currentSession(): StoredSession? = sessionFlow.first()

    suspend fun saveSession(session: StoredSession) {
        val encryptedAccess = cipher.encrypt(session.accessToken)
        val encryptedRefresh = cipher.encrypt(session.refreshToken)
        dataStore.edit { prefs ->
            prefs[KEY_USER_ID] = session.userId
            prefs[KEY_USER_EMAIL] = session.email
            prefs[KEY_ENCRYPTED_ACCESS_TOKEN] = encryptedAccess
            prefs[KEY_ENCRYPTED_REFRESH_TOKEN] = encryptedRefresh
        }
    }

    /** Atualiza os tokens cifrados após uma renovação automática (`POST /api/auth/refresh`). */
    suspend fun updateTokens(accessToken: String, refreshToken: String) {
        val encryptedAccess = cipher.encrypt(accessToken)
        val encryptedRefresh = cipher.encrypt(refreshToken)
        dataStore.edit { prefs ->
            if (prefs[KEY_USER_ID] != null) {
                prefs[KEY_ENCRYPTED_ACCESS_TOKEN] = encryptedAccess
                prefs[KEY_ENCRYPTED_REFRESH_TOKEN] = encryptedRefresh
            }
        }
    }

    suspend fun setLastUsedBoardId(boardId: Long?) {
        dataStore.edit { prefs ->
            if (boardId == null) {
                prefs.remove(KEY_LAST_USED_BOARD_ID)
            } else {
                prefs[KEY_LAST_USED_BOARD_ID] = boardId
            }
        }
    }

    suspend fun clear() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_USER_ID)
            prefs.remove(KEY_USER_EMAIL)
            prefs.remove(KEY_ENCRYPTED_ACCESS_TOKEN)
            prefs.remove(KEY_ENCRYPTED_REFRESH_TOKEN)
            prefs.remove(KEY_LAST_USED_BOARD_ID)
        }
    }

    /**
     * Termina a sessão (ADR-0007, ADR-0008, issue #21):
     * 1. Tenta revogar o refresh token no backend (ignorando falhas de rede para não bloquear a saída).
     * 2. Apaga os tokens e preferências do DataStore.
     * 3. Limpa a cache local Room do utilizador anterior.
     */
    suspend fun logout(
        revokeRemote: suspend (refreshToken: String) -> Unit = {},
        clearLocalCache: suspend () -> Unit = {},
    ) {
        val refreshToken = currentSession()?.refreshToken
        try {
            if (!refreshToken.isNullOrBlank()) {
                runCatching { revokeRemote(refreshToken) }
            }
        } finally {
            clear()
            clearLocalCache()
        }
    }

    private fun Preferences.readDecryptedSession(): StoredSession? {
        val userId = this[KEY_USER_ID] ?: return null
        val email = this[KEY_USER_EMAIL] ?: return null
        val encryptedAccess = this[KEY_ENCRYPTED_ACCESS_TOKEN] ?: return null
        val encryptedRefresh = this[KEY_ENCRYPTED_REFRESH_TOKEN] ?: return null

        val accessToken = cipher.decryptOrNull(encryptedAccess) ?: return null
        val refreshToken = cipher.decryptOrNull(encryptedRefresh) ?: return null

        return StoredSession(
            userId = userId,
            email = email,
            accessToken = accessToken,
            refreshToken = refreshToken,
        )
    }

    companion object {
        const val DATASTORE_FILE_NAME = "flowtask_session"

        private val KEY_USER_ID = longPreferencesKey("user_id")
        private val KEY_USER_EMAIL = stringPreferencesKey("user_email")
        private val KEY_ENCRYPTED_ACCESS_TOKEN = stringPreferencesKey("enc_access_token")
        private val KEY_ENCRYPTED_REFRESH_TOKEN = stringPreferencesKey("enc_refresh_token")
        private val KEY_LAST_USED_BOARD_ID = longPreferencesKey("last_used_board_id")

        fun create(
            context: Context,
            cipher: SecretCipher = AndroidKeystoreSecretCipher(),
        ): SessionStore {
            val appContext = context.applicationContext
            val store = PreferenceDataStoreFactory.create {
                appContext.preferencesDataStoreFile(DATASTORE_FILE_NAME)
            }
            return SessionStore(dataStore = store, cipher = cipher)
        }
    }
}
