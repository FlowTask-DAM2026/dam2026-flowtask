package pt.uptomar.dam2026.flowtask.data.remote

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

// DTOs e interface Retrofit para autenticação (`/api/auth/**`, ADR-0007, issues #16, #19 e #20).

@Serializable
data class RegisterRequestDto(
    val email: String,
    val password: String,
)

@Serializable
data class LoginRequestDto(
    val email: String,
    val password: String,
)

@Serializable
data class GoogleLoginRequestDto(
    val idToken: String,
)

@Serializable
data class RefreshRequestDto(
    val refreshToken: String,
)

@Serializable
data class AuthUserDto(
    val id: Long,
    val email: String,
)

@Serializable
data class AuthResponseDto(
    val accessToken: String,
    val refreshToken: String,
    val expiraEmSegundos: Long,
    val utilizador: AuthUserDto,
)

interface AuthApi {

    @POST("api/auth/registo")
    suspend fun register(@Body request: RegisterRequestDto): AuthResponseDto

    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequestDto): AuthResponseDto

    @POST("api/auth/google")
    suspend fun loginWithGoogle(@Body request: GoogleLoginRequestDto): AuthResponseDto

    @POST("api/auth/refresh")
    suspend fun refresh(@Body request: RefreshRequestDto): AuthResponseDto

    @POST("api/auth/logout")
    suspend fun logout(@Body request: RefreshRequestDto): Response<Unit>
}
