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
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.security.oauth2.jwt.JwtTimestampValidator
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder
import pt.uptomar.dam2026.flowtask.backend.config.FlowTaskProperties
import pt.uptomar.dam2026.flowtask.backend.error.UnauthorizedException

/**
 * Issue 2.5 (#19): validação criptográfica de assinatura RS256, emissor, audience (`GOOGLE_CLIENT_ID`)
 * e `email_verified` nos ID tokens da Google.
 */
class GoogleIdTokenVerifierTest {

    private val now = Instant.parse("2026-12-15T11:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val clientId = "flowtask-web-client.apps.googleusercontent.com"

    private val keyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
    private val publicKey = keyPair.public as RSAPublicKey
    private val privateKey = keyPair.private as RSAPrivateKey

    private val encoder = NimbusJwtEncoder(
        ImmutableJWKSet<SecurityContext>(
            JWKSet(RSAKey.Builder(publicKey).privateKey(privateKey).keyID("google-test-key").build()),
        ),
    )

    private val decoder = NimbusJwtDecoder.withPublicKey(publicKey).build().apply {
        setJwtValidator(JwtTimestampValidator().apply { setClock(clock) })
    }

    private val verifier = JwksGoogleIdTokenVerifier(
        properties = FlowTaskProperties(google = FlowTaskProperties.Google(clientId = clientId)),
        clock = clock,
    )

    @Test
    fun `accepts valid Google ID token signed with expected issuer and audience`() {
        val token = signToken(issuer = "https://accounts.google.com", audience = clientId)

        val identity = verifier.verifyWithDecoder(token, decoder)

        assertEquals("ana.google@example.pt", identity.email)
        assertTrue(identity.emailVerified)
    }

    @Test
    fun `rejects token issued for another client ID or invalid issuer or invalid signature with 401`() {
        val wrongAudience = signToken(issuer = "https://accounts.google.com", audience = "outro-client-id")
        val wrongIssuer = signToken(issuer = "https://evil.example.com", audience = clientId)
        val unverifiedEmail = signToken(issuer = "https://accounts.google.com", audience = clientId, emailVerified = false)
        val expired = signToken(
            issuer = "https://accounts.google.com",
            audience = clientId,
            issuedAt = now.minusSeconds(600),
            expiresAt = now.minusSeconds(120),
        )

        assertFailsWith<UnauthorizedException> { verifier.verifyWithDecoder(wrongAudience, decoder) }
        assertFailsWith<UnauthorizedException> { verifier.verifyWithDecoder(wrongIssuer, decoder) }
        assertFailsWith<UnauthorizedException> { verifier.verifyWithDecoder(unverifiedEmail, decoder) }
        assertFailsWith<UnauthorizedException> { verifier.verifyWithDecoder(expired, decoder) }
        assertFailsWith<UnauthorizedException> { verifier.verifyWithDecoder("token.invalido.aqui", decoder) }
    }

    @Test
    fun `rejects Google login with 401 when GOOGLE_CLIENT_ID is not configured`() {
        val unconfigured = JwksGoogleIdTokenVerifier(FlowTaskProperties(), clock)
        val token = signToken(issuer = "https://accounts.google.com", audience = clientId)

        assertFailsWith<UnauthorizedException> { unconfigured.verifyWithDecoder(token, decoder) }
    }

    private fun signToken(
        issuer: String,
        audience: String,
        email: String = "ana.google@example.pt",
        emailVerified: Boolean = true,
        issuedAt: Instant = now,
        expiresAt: Instant = now.plusSeconds(300),
    ): String {
        val claims = JwtClaimsSet.builder()
            .issuer(issuer)
            .subject("google-sub-123")
            .audience(listOf(audience))
            .claim("email", email)
            .claim("email_verified", emailVerified)
            .issuedAt(issuedAt)
            .expiresAt(expiresAt)
            .build()
        return encoder.encode(JwtEncoderParameters.from(claims)).tokenValue
    }
}
