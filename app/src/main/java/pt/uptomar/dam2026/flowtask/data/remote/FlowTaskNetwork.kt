package pt.uptomar.dam2026.flowtask.data.remote

import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import pt.uptomar.dam2026.flowtask.BuildConfig
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/**
 * Fábrica central da camada de rede com Retrofit + OkHttp + `kotlinx.serialization` (ADR-0003,
 * ADR-0007, ADR-0013, issue #20).
 *
 * - Usa timeouts de 60 segundos para acomodar o arranque a frio do backend no plano gratuito do
 *   Render (ADR-0004).
 * - Junta `Authorization: Bearer` automaticamente e renova o access token com o refresh token sem
 *   intervenção do utilizador.
 * - Oculta o cabeçalho `Authorization` nos logs de debug para nunca escrever tokens no Logcat.
 */
class FlowTaskNetwork(
    baseUrl: String = BuildConfig.API_BASE_URL,
    tokenProvider: AuthTokenProvider,
    val json: Json = defaultJson,
    enableDebugLogging: Boolean = BuildConfig.DEBUG,
    timeoutSeconds: Long = TIMEOUT_SECONDS,
) {

    private val normalizedBaseUrl = baseUrl.trimEnd('/') + "/"

    private val refreshClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(timeoutSeconds, TimeUnit.SECONDS)
        .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
        .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)
        .apply {
            if (enableDebugLogging) {
                addInterceptor(createLoggingInterceptor())
            }
        }
        .build()

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(refreshClient.connectionPool)
        .connectTimeout(timeoutSeconds, TimeUnit.SECONDS)
        .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
        .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)
        .addInterceptor(AuthHeaderInterceptor(tokenProvider))
        .authenticator(
            TokenRefreshAuthenticator(
                tokenProvider = tokenProvider,
                refreshTokens = ::performSynchronousRefresh,
            ),
        )
        .apply {
            if (enableDebugLogging) {
                addInterceptor(createLoggingInterceptor())
            }
        }
        .build()

    private val retrofit: Retrofit = Retrofit.Builder()
        .baseUrl(normalizedBaseUrl)
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory(JSON_MEDIA_TYPE))
        .build()

    val authApi: AuthApi = retrofit.create(AuthApi::class.java)
    val boardApi: BoardApi = retrofit.create(BoardApi::class.java)
    val taskApi: TaskApi = retrofit.create(TaskApi::class.java)
    val eventApi: EventApi = retrofit.create(EventApi::class.java)
    val voiceApi: VoiceApi = retrofit.create(VoiceApi::class.java)

    private fun performSynchronousRefresh(refreshToken: String): AuthResponseDto {
        val payload = json.encodeToString(RefreshRequestDto(refreshToken = refreshToken))
        val request = Request.Builder()
            .url("${normalizedBaseUrl}api/auth/refresh")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        refreshClient.newCall(request).execute().use { response ->
            val rawBody = response.body.string()
            if (!response.isSuccessful) {
                throw parseErrorBody(response.code, rawBody, json)
            }
            return json.decodeFromString<AuthResponseDto>(rawBody)
        }
    }

    private fun createLoggingInterceptor(): HttpLoggingInterceptor =
        HttpLoggingInterceptor().apply {
            redactHeader("Authorization")
            level = HttpLoggingInterceptor.Level.BASIC
        }

    companion object {
        const val TIMEOUT_SECONDS = 60L
        private val JSON_MEDIA_TYPE = "application/json; charset=UTF-8".toMediaType()

        val defaultJson: Json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        }
    }
}
