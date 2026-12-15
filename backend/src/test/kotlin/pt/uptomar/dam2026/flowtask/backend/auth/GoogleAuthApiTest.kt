package pt.uptomar.dam2026.flowtask.backend.auth

import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.source.ImmutableJWKSet
import com.nimbusds.jose.proc.SecurityContext
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey
import java.time.Clock
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.context.annotation.Primary
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import pt.uptomar.dam2026.flowtask.backend.TestcontainersConfiguration
import pt.uptomar.dam2026.flowtask.backend.board.BoardRepository
import pt.uptomar.dam2026.flowtask.backend.config.FlowTaskProperties
import pt.uptomar.dam2026.flowtask.backend.user.UserRepository
import tools.jackson.databind.ObjectMapper

/**
 * Issue 2.5 (#19): testes de integração de `POST /api/auth/google` contra PostgreSQL real usando
 * tokens RS256 assinados por um par de chaves RSA de teste.
 */
@SpringBootTest(
    properties = [
        "JWT_SECRET=segredo-de-teste-com-pelo-menos-32-bytes-hs256",
        "GOOGLE_CLIENT_ID=${GoogleAuthApiTest.CLIENT_ID}",
    ],
)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class, GoogleAuthApiTest.TestGoogleKeysConfig::class)
class GoogleAuthApiTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val users: UserRepository,
    @Autowired private val boards: BoardRepository,
    @Autowired private val objectMapper: ObjectMapper,
    @Autowired private val jdbc: JdbcTemplate,
) {

    @TestConfiguration(proxyBeanMethods = false)
    class TestGoogleKeysConfig {
        @Bean
        @Primary
        fun testGoogleIdTokenVerifier(
            properties: FlowTaskProperties,
            clockProvider: ObjectProvider<Clock>,
        ): GoogleIdTokenVerifier {
            val delegate = JwksGoogleIdTokenVerifier(
                properties = properties,
                clock = clockProvider.getIfAvailable { Clock.systemUTC() },
            )
            val decoder = NimbusJwtDecoder.withPublicKey(PUBLIC_KEY).build()
            return object : GoogleIdTokenVerifier {
                override fun verify(idToken: String): VerifiedGoogleIdentity =
                    delegate.verifyWithDecoder(idToken, decoder)
            }
        }
    }

    @AfterEach
    fun cleanDatabase() {
        jdbc.update("delete from users")
    }

    @Test
    fun `first Google login creates user with Pessoal board and returns FlowTask JWT accepted by API`() {
        val idToken = signGoogleToken(email = "novo.google@example.pt", audience = CLIENT_ID)

        val json = mockMvc.post("/api/auth/google") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "idToken": "$idToken" }"""
        }.andExpect {
            status { isOk() }
            jsonPath("$.utilizador.email") { value("novo.google@example.pt") }
            jsonPath("$.accessToken") { isNotEmpty() }
            jsonPath("$.refreshToken") { isNotEmpty() }
        }.andReturn().response.contentAsString

        val auth = objectMapper.readValue(json, AuthResponse::class.java)
        val user = users.findByEmailIgnoreCase("novo.google@example.pt")
        assertNotNull(user)
        assertNull(user.passwordHash)
        assertEquals(listOf("Pessoal"), boards.findAllByOwnerIdOrderByCreatedAtAscIdAsc(user.id!!).map { it.name })

        mockMvc.get("/api/boards") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${auth.accessToken}")
        }.andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(1) }
            jsonPath("$[0].nome") { value("Pessoal") }
        }
    }

    @Test
    fun `Google login links to an existing account by email without duplicating user or boards`() {
        mockMvc.post("/api/auth/registo") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "email": "existente@example.pt", "password": "password123" }"""
        }.andExpect { status { isCreated() } }

        val idToken = signGoogleToken(email = "EXISTENTE@example.pt", audience = CLIENT_ID)

        mockMvc.post("/api/auth/google") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "idToken": "$idToken" }"""
        }.andExpect {
            status { isOk() }
            jsonPath("$.utilizador.email") { value("existente@example.pt") }
        }

        assertEquals(1L, users.count())
        val user = users.findByEmailIgnoreCase("existente@example.pt")!!
        assertEquals(1, boards.findAllByOwnerIdOrderByCreatedAtAscIdAsc(user.id!!).size)
    }

    @Test
    fun `invalid Google token or token from another client returns 401`() {
        val otherClientToken = signGoogleToken(email = "ana@example.pt", audience = "outro-client.apps.googleusercontent.com")

        mockMvc.post("/api/auth/google") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "idToken": "$otherClientToken" }"""
        }.andExpect {
            status { isUnauthorized() }
            jsonPath("$.codigo") { value("NAO_AUTENTICADO") }
        }

        mockMvc.post("/api/auth/google") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "idToken": "nao-e-um-jwt-valido" }"""
        }.andExpect {
            status { isUnauthorized() }
            jsonPath("$.codigo") { value("NAO_AUTENTICADO") }
        }
    }

    private fun signGoogleToken(email: String, audience: String): String {
        val now = Instant.now()
        val claims = JwtClaimsSet.builder()
            .issuer("https://accounts.google.com")
            .subject("google-uid-${email.hashCode()}")
            .audience(listOf(audience))
            .claim("email", email)
            .claim("email_verified", true)
            .issuedAt(now)
            .expiresAt(now.plusSeconds(300))
            .build()
        return ENCODER.encode(JwtEncoderParameters.from(claims)).tokenValue
    }

    companion object {
        const val CLIENT_ID = "flowtask-web-client.apps.googleusercontent.com"
        private val KEY_PAIR = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val PUBLIC_KEY: RSAPublicKey = KEY_PAIR.public as RSAPublicKey
        private val PRIVATE_KEY: RSAPrivateKey = KEY_PAIR.private as RSAPrivateKey
        private val ENCODER = NimbusJwtEncoder(
            ImmutableJWKSet<SecurityContext>(
                JWKSet(RSAKey.Builder(PUBLIC_KEY).privateKey(PRIVATE_KEY).keyID("google-int-key").build()),
            ),
        )
    }
}
