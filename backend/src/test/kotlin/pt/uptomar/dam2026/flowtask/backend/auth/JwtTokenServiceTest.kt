package pt.uptomar.dam2026.flowtask.backend.auth

import jakarta.validation.Validation
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test
import pt.uptomar.dam2026.flowtask.backend.config.FlowTaskProperties
import pt.uptomar.dam2026.flowtask.backend.user.User
import tools.jackson.databind.ObjectMapper

/** Issue 2.1 (#16): emissão e validação de access tokens JWT assinados com HS256 e validação de DTOs. */
class JwtTokenServiceTest {

    private val fixedInstant = Instant.parse("2026-12-14T23:00:00Z")
    private val clock = Clock.fixed(fixedInstant, ZoneOffset.UTC)

    @Test
    fun `issues a 15-minute HS256 JWT with the user id as sub and email claim`() {
        val properties = FlowTaskProperties(
            jwt = FlowTaskProperties.Jwt(secret = "segredo-de-teste-com-pelo-menos-32-bytes-hs256"),
        )
        val service = JwtTokenService(properties, clock)
        val user = User(email = "ana@example.pt").apply { id = 42L }

        val issued = service.issueAccessToken(user)
        val decoded = service.decode(issued.token)

        assertEquals(900L, issued.expiresInSeconds)
        assertEquals("42", decoded.subject)
        assertEquals("ana@example.pt", decoded.getClaimAsString("email"))
        assertEquals(fixedInstant, decoded.issuedAt)
        assertEquals(fixedInstant.plusSeconds(900), decoded.expiresAt)
    }

    @Test
    fun `rejects empty or short JWT_SECRET when issuing tokens`() {
        val service = JwtTokenService(FlowTaskProperties(jwt = FlowTaskProperties.Jwt(secret = "curto")), clock)
        val user = User(email = "ana@example.pt").apply { id = 1L }

        assertFailsWith<IllegalStateException> {
            service.issueAccessToken(user)
        }
    }

    @Test
    fun `RegisterRequest trims surrounding spaces from email during JSON deserialization before validation`() {
        val mapper = ObjectMapper()
        val parsed = mapper.readValue(
            """{ "email": "  Ana.Martins@Example.pt ", "password": "password123" }""",
            RegisterRequest::class.java,
        )

        Validation.buildDefaultValidatorFactory().use { factory ->
            val violations = factory.validator.validate(parsed)
            assertTrue(violations.isEmpty(), "Violations: $violations")
            assertEquals("Ana.Martins@Example.pt", parsed.email)
        }
    }
}
