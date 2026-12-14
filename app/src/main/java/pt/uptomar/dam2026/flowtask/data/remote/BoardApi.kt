package pt.uptomar.dam2026.flowtask.data.remote

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

// DTOs e interface Retrofit para boards Kanban (`/api/boards/**`, ADR-0010, issues #10 e #20).

@Serializable
data class BoardRequestDto(
    val nome: String,
)

@Serializable
data class BoardResponseDto(
    val id: Long,
    val nome: String,
    val criadoEm: String,
    val atualizadoEm: String,
)

interface BoardApi {

    @GET("api/boards")
    suspend fun listBoards(): List<BoardResponseDto>

    @POST("api/boards")
    suspend fun createBoard(@Body request: BoardRequestDto): BoardResponseDto

    @GET("api/boards/{id}")
    suspend fun getBoard(@Path("id") id: Long): BoardResponseDto

    @PUT("api/boards/{id}")
    suspend fun renameBoard(@Path("id") id: Long, @Body request: BoardRequestDto): BoardResponseDto

    @DELETE("api/boards/{id}")
    suspend fun deleteBoard(@Path("id") id: Long): Response<Unit>
}
