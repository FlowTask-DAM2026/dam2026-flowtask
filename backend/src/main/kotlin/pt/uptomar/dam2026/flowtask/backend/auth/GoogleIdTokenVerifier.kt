package pt.uptomar.dam2026.flowtask.backend.auth

import java.time.Clock
import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtException
import org.springframework.security.oauth2.jwt.JwtTimestampValidator
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.stereotype.Component
import pt.uptomar.dam2026.flowtask.backend.config.FlowTaskProperties
import pt.uptomar.dam2026.flowtask.backend.error.UnauthorizedException

/** Identidade verificada extraída de um ID token válido da Google (ADR-0007, issue #19). */
data class VerifiedGoogleIdentity(
    val email: String,
    val emailVerified: Boolean,
)

/** Valida um ID token recebido de `POST /api/auth/google` (assinatura, emissor e audience). */
interface GoogleIdTokenVerifier {
    fun verify(idToken: String): VerifiedGoogleIdentity
}

/**
 * Validação de ID tokens da Google contra o conjunto público JWKS oficial da Google usando o
 * [NimbusJwtDecoder] já incluído no Spring Security OAuth2 Resource Server (ADR-0007, issue #19).
 */
@Component
class JwksGoogleIdTokenVerifier(
    private val properties: FlowTaskProperties,
    private val clock: Clock,
) : GoogleIdTokenVerifier {
    @Autowired
    constructor(
        properties: FlowTaskProperties,
        clockProvider: ObjectProvider<Clock>,
    ) : this(properties, clockProvider.getIfAvailable { Clock.systemUTC() })

    private val defaultDecoder: JwtDecoder by lazy {
        NimbusJwtDecoder.withJwkSetUri(GOOGLE_JWKS_URI).build().apply {
            val timestampValidator = JwtTimestampValidator().apply { setClock(clock) }
            setJwtValidator(timestampValidator)
        }
    }

    override fun verify(idToken: String): VerifiedGoogleIdentity =
        verifyWithDecoder(idToken, defaultDecoder)

    internal fun verifyWithDecoder(idToken: String, decoder: JwtDecoder): VerifiedGoogleIdentity {
        val expectedClientId = properties.google.clientId.trim()
        if (expectedClientId.isEmpty()) {
            throw UnauthorizedException("O login com Google não está configurado no servidor.")
        }

        val jwt = try {
            decoder.decode(idToken)
        } catch (_: JwtException) {
            throw invalidGoogleToken()
        } catch (_: IllegalArgumentException) {
            throw invalidGoogleToken()
        }

        val issuer = jwt.issuer?.toString()
        if (issuer !in ACCEPTED_ISSUERS) {
            throw invalidGoogleToken()
        }

        val audiences = jwt.audience.orEmpty()
        if (expectedClientId !in audiences) {
            throw invalidGoogleToken()
        }

        val email = jwt.getClaimAsString("email")?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw invalidGoogleToken()
        val emailVerified = jwt.getClaimAsBoolean("email_verified") == true
        if (!emailVerified) {
            throw UnauthorizedException("A conta Google tem de ter o email verificado.")
        }

        return VerifiedGoogleIdentity(email = email, emailVerified = true)
    }

    private fun invalidGoogleToken() =
        UnauthorizedException("Token Google inválido, expirado ou de outra aplicação.")

    companion object {
        const val GOOGLE_JWKS_URI = "https://www.googleapis.com/oauth2/v3/certs"
        val ACCEPTED_ISSUERS = setOf("https://accounts.google.com", "accounts.google.com")
    }
}
