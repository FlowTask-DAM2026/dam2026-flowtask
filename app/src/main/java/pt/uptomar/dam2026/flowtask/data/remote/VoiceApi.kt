package pt.uptomar.dam2026.flowtask.data.remote

import kotlinx.serialization.Serializable
import okhttp3.MultipartBody
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part

// DTO e interface Retrofit para transcrição de voz (`/api/voice/transcribe`, ADR-0005, issues #20 e #35).

@Serializable
data class VoiceTranscriptionResponseDto(
    val texto: String,
)

interface VoiceApi {

    @Multipart
    @POST("api/voice/transcribe")
    suspend fun transcribe(@Part audio: MultipartBody.Part): VoiceTranscriptionResponseDto
}
