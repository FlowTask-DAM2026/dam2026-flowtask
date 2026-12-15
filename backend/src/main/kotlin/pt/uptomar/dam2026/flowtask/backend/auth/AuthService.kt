package pt.uptomar.dam2026.flowtask.backend.auth

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Clock
import java.time.Duration
import java.util.Base64
import java.util.HexFormat
import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import pt.uptomar.dam2026.flowtask.backend.board.Board
import pt.uptomar.dam2026.flowtask.backend.board.BoardRepository
import pt.uptomar.dam2026.flowtask.backend.error.ConflictException
import pt.uptomar.dam2026.flowtask.backend.error.UnauthorizedException
import pt.uptomar.dam2026.flowtask.backend.user.User
import pt.uptomar.dam2026.flowtask.backend.user.UserRepository

/**
 * Registo, login, renovação de sessão e logout com email e password (ADR-0007, ADR-0010, issue #16).
 *
 * - As passwords são guardadas como hash BCrypt.
 * - Os refresh tokens são valores aleatórios de 256 bits; na base de dados guarda-se apenas o hash
 *   SHA-256 hexadecimal (`refresh_tokens.token_hash`), revogado na rotação ou no logout.
 * - Cada utilizador novo recebe automaticamente o board inicial `"Pessoal"` (ADR-0010).
 */
@Service
@Transactional
class AuthService(
    private val users: UserRepository,
    private val boards: BoardRepository,
    private val refreshTokens: RefreshTokenRepository,
    private val passwordEncoder: PasswordEncoder,
    private val jwtTokens: JwtTokenService,
    private val googleVerifier: GoogleIdTokenVerifier,
    private val clock: Clock,
) {
    @Autowired
    constructor(
        users: UserRepository,
        boards: BoardRepository,
        refreshTokens: RefreshTokenRepository,
        passwordEncoder: PasswordEncoder,
        jwtTokens: JwtTokenService,
        googleVerifier: GoogleIdTokenVerifier,
        clockProvider: ObjectProvider<Clock>,
    ) : this(
        users = users,
        boards = boards,
        refreshTokens = refreshTokens,
        passwordEncoder = passwordEncoder,
        jwtTokens = jwtTokens,
        googleVerifier = googleVerifier,
        clock = clockProvider.getIfAvailable { Clock.systemUTC() },
    )

    private val secureRandom = SecureRandom()

    fun register(request: RegisterRequest): AuthResponse {
        val email = request.email!!.trim().lowercase()
        if (users.existsByEmailIgnoreCase(email)) {
            throw emailTaken()
        }

        val user = try {
            users.saveAndFlush(
                User(
                    email = email,
                    passwordHash = passwordEncoder.encode(request.password!!),
                ),
            )
        } catch (_: DataIntegrityViolationException) {
            throw emailTaken()
        }

        boards.save(Board(owner = user, name = DEFAULT_BOARD_NAME))
        return issueSession(user)
    }

    fun login(request: LoginRequest): AuthResponse {
        val email = request.email!!.trim()
        val user = users.findByEmailIgnoreCase(email) ?: throw invalidCredentials()
        val hash = user.passwordHash ?: throw invalidCredentials()
        if (!passwordEncoder.matches(request.password!!, hash)) {
            throw invalidCredentials()
        }
        return issueSession(user)
    }

    /**
     * Valida o ID token da Google e devolve o par de tokens próprio da FlowTask (ADR-0007, issue #19).
     *
     * Se o email já existir, associa à conta existente; caso contrário, cria um utilizador sem
     * password e o board inicial `"Pessoal"`.
     */
    fun loginWithGoogle(request: GoogleLoginRequest): AuthResponse {
        val verified = googleVerifier.verify(request.idToken!!.trim())
        val email = verified.email.trim().lowercase()
        val existing = users.findByEmailIgnoreCase(email)
        val user = if (existing != null) {
            existing
        } else {
            val created = users.saveAndFlush(User(email = email, passwordHash = null))
            boards.save(Board(owner = created, name = DEFAULT_BOARD_NAME))
            created
        }
        return issueSession(user)
    }

    fun refresh(request: RefreshRequest): AuthResponse {
        val now = clock.instant()
        val tokenHash = sha256Hex(request.refreshToken!!.trim())
        val stored = refreshTokens.findByTokenHash(tokenHash) ?: throw invalidRefreshToken()

        if (stored.revokedAt != null || !stored.expiresAt.isAfter(now)) {
            throw invalidRefreshToken()
        }

        // Rotação do refresh token: o token usado fica revogado e emite-se um par novo.
        stored.revokedAt = now
        refreshTokens.saveAndFlush(stored)
        return issueSession(stored.user)
    }

    fun logout(request: RefreshRequest) {
        val tokenHash = sha256Hex(request.refreshToken!!.trim())
        val stored = refreshTokens.findByTokenHash(tokenHash) ?: return
        if (stored.revokedAt == null) {
            stored.revokedAt = clock.instant()
            refreshTokens.save(stored)
        }
    }

    private fun issueSession(user: User): AuthResponse {
        val access = jwtTokens.issueAccessToken(user)
        val rawRefresh = generateRawRefreshToken()
        refreshTokens.save(
            RefreshToken(
                user = user,
                tokenHash = sha256Hex(rawRefresh),
                expiresAt = clock.instant().plus(REFRESH_TOKEN_TTL),
            ),
        )
        return AuthResponse(
            accessToken = access.token,
            refreshToken = rawRefresh,
            expiraEmSegundos = access.expiresInSeconds,
            utilizador = AuthUserResponse(
                id = user.id!!,
                email = user.email,
            ),
        )
    }

    private fun generateRawRefreshToken(): String {
        val bytes = ByteArray(REFRESH_TOKEN_BYTES)
        secureRandom.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    private fun emailTaken() = ConflictException("Já existe uma conta com este email.")

    private fun invalidCredentials() = UnauthorizedException("Email ou password incorretos.")

    private fun invalidRefreshToken() =
        UnauthorizedException("Sessão inválida ou expirada. Inicia sessão novamente.")

    companion object {
        const val DEFAULT_BOARD_NAME = "Pessoal"
        private const val REFRESH_TOKEN_BYTES = 32
        val REFRESH_TOKEN_TTL: Duration = Duration.ofDays(30)

        internal fun sha256Hex(rawToken: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(rawToken.toByteArray(StandardCharsets.UTF_8))
            return HexFormat.of().formatHex(digest)
        }
    }
}
