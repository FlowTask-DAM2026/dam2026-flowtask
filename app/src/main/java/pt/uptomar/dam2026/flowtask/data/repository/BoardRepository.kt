package pt.uptomar.dam2026.flowtask.data.repository

import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.Json
import pt.uptomar.dam2026.flowtask.data.local.BoardDao
import pt.uptomar.dam2026.flowtask.data.local.BoardEntity
import pt.uptomar.dam2026.flowtask.data.local.BoardWithTaskCount
import pt.uptomar.dam2026.flowtask.data.remote.BoardApi
import pt.uptomar.dam2026.flowtask.data.remote.BoardRequestDto
import pt.uptomar.dam2026.flowtask.data.remote.BoardResponseDto
import pt.uptomar.dam2026.flowtask.data.remote.FlowTaskNetwork
import pt.uptomar.dam2026.flowtask.data.remote.requireSuccess

/**
 * Contrato de acesso aos boards consumido pelos ViewModels (ADR-0008, ADR-0013, issue #25).
 */
interface BoardGateway {
    fun observeBoards(): Flow<List<BoardEntity>>

    fun observeBoardsWithTaskCounts(): Flow<List<BoardWithTaskCount>>

    fun observeBoard(id: Long): Flow<BoardEntity?>

    suspend fun refreshBoards(): RepositoryResult<List<BoardEntity>>

    suspend fun createBoard(name: String): RepositoryResult<BoardEntity>

    suspend fun renameBoard(id: Long, name: String): RepositoryResult<BoardEntity>

    suspend fun deleteBoard(id: Long): RepositoryResult<Unit>
}

/**
 * Repositório de boards Kanban segundo a abordagem **online primeiro** com cache Room (ADR-0008,
 * issue #25):
 * - A UI observa sempre o [BoardDao]; [refreshBoards] busca ao backend e substitui a cache.
 * - Criar, renomear e apagar contactam o backend primeiro e só gravam no Room em caso de sucesso.
 * - Sem rede, devolve [RepositoryResult.Error] sem apagar a cache existente.
 */
class BoardRepository(
    private val boardApi: BoardApi,
    private val boardDao: BoardDao,
    private val json: Json = FlowTaskNetwork.defaultJson,
) : BoardGateway {

    override fun observeBoards(): Flow<List<BoardEntity>> = boardDao.observeAll()

    override fun observeBoardsWithTaskCounts(): Flow<List<BoardWithTaskCount>> =
        boardDao.observeAllWithTaskCounts()

    override fun observeBoard(id: Long): Flow<BoardEntity?> = boardDao.observeById(id)

    override suspend fun refreshBoards(): RepositoryResult<List<BoardEntity>> =
        runRepositoryCall(json) {
            val entities = boardApi.listBoards().map { it.toEntity() }
            boardDao.replaceAll(entities)
            entities
        }

    override suspend fun createBoard(name: String): RepositoryResult<BoardEntity> =
        runRepositoryCall(json) {
            val created = boardApi.createBoard(BoardRequestDto(nome = name.trim())).toEntity()
            boardDao.upsert(created)
            created
        }

    override suspend fun renameBoard(id: Long, name: String): RepositoryResult<BoardEntity> =
        runRepositoryCall(json) {
            val updated = boardApi.renameBoard(id, BoardRequestDto(nome = name.trim())).toEntity()
            boardDao.upsert(updated)
            updated
        }

    override suspend fun deleteBoard(id: Long): RepositoryResult<Unit> =
        runRepositoryCall(json) {
            boardApi.deleteBoard(id).requireSuccess(json)
            boardDao.deleteById(id)
        }
}

/** Implementação provisória sem rede usada em pré-visualizações e testes de navegação. */
object EmptyBoardGateway : BoardGateway {
    override fun observeBoards(): Flow<List<BoardEntity>> = flowOf(emptyList())
    override fun observeBoardsWithTaskCounts(): Flow<List<BoardWithTaskCount>> = flowOf(emptyList())
    override fun observeBoard(id: Long): Flow<BoardEntity?> = flowOf(null)
    override suspend fun refreshBoards(): RepositoryResult<List<BoardEntity>> =
        RepositoryResult.Success(emptyList())
    override suspend fun createBoard(name: String): RepositoryResult<BoardEntity> =
        RepositoryResult.Error("Sem ligação ao servidor.")
    override suspend fun renameBoard(id: Long, name: String): RepositoryResult<BoardEntity> =
        RepositoryResult.Error("Sem ligação ao servidor.")
    override suspend fun deleteBoard(id: Long): RepositoryResult<Unit> =
        RepositoryResult.Error("Sem ligação ao servidor.")
}

internal fun BoardResponseDto.toEntity(): BoardEntity = BoardEntity(
    id = id,
    name = nome,
    createdAt = Instant.parse(criadoEm),
    updatedAt = Instant.parse(atualizadoEm),
)
