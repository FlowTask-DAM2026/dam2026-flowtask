package pt.uptomar.dam2026.flowtask.data.remote

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

// DTOs e interface Retrofit para eventos do calendário (`/api/events/**`, ADR-0010, issues #12 e #20).

@Serializable
enum class RemoteEventType {
    EVENTO,
    REUNIAO,
}

@Serializable
data class EventRequestDto(
    val tipo: RemoteEventType? = null,
    val titulo: String? = null,
    val data: String,
    val horaInicio: String,
    val horaFim: String? = null,
    val local: String? = null,
    val descricao: String? = null,
)

@Serializable
data class EventResponseDto(
    val id: Long,
    val titulo: String,
    val data: String,
    val horaInicio: String,
    val horaFim: String,
    val local: String? = null,
    val descricao: String? = null,
    val criadoEm: String,
    val atualizadoEm: String,
)

interface EventApi {

    @GET("api/events")
    suspend fun listEvents(
        @Query("de") fromDate: String,
        @Query("ate") toDate: String,
    ): List<EventResponseDto>

    @POST("api/events")
    suspend fun createEvent(@Body request: EventRequestDto): EventResponseDto

    @GET("api/events/{id}")
    suspend fun getEvent(@Path("id") id: Long): EventResponseDto

    @PUT("api/events/{id}")
    suspend fun updateEvent(
        @Path("id") id: Long,
        @Body request: EventRequestDto,
    ): EventResponseDto

    @DELETE("api/events/{id}")
    suspend fun deleteEvent(@Path("id") id: Long): Response<Unit>
}
