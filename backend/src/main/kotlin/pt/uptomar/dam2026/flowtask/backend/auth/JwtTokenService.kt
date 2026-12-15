package pt.uptomar.dam2026.flowtask.backend.auth

import com.nimbusds.jose.jwk.source.ImmutableSecret
import com.nimbusds.jose.proc.SecurityContext
import java.nio.charset.StandardCharsets
import java.time.Clock
import java.time.Duration
import javax.crypto.spec.SecretKeySpec
import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.security.oauth2.jwt.JwtIssuerValidator
import org.springframework.security.oauth2.jwt.JwtTimestampValidator
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder
import org.springframework.stereotype.Service
import pt.uptomar.dam2026.flowtask.backend.config.FlowTaskProperties
import pt.uptomar.dam2026.flowtask.backend.user.User

/**
 * Emissão e validação de access tokens JWT assinados com HMAC-SHA256 a partir de `JWT_SECRET`
 * (ADR-0007, issue #16).
 *
 * O `sub` do token leva sempre o id numérico do utilizador, tal como [userId] espera nos
 * controladores.
 */
@Service
class JwtTokenService(
    private val properties: FlowTaskProperties,
    private val clock: Clock,
) {
    @Autowired
    constructor(
        properties: FlowTaskProperties,
        clockProvider: ObjectProvider<Clock>,
    ) : this(properties, clockProvider.getIfAvailable { Clock.systemUTC() })

    fun issueAccessToken(user: User): IssuedAccessToken {
        val userId = requireNotNull(user.id) { "O utilizador tem de estar gravado antes de emitir um JWT." }
        val issuedAt = clock.instant()
        val expiresAt = issuedAt.plus(ACCESS_TOKEN_TTL)
        val header = JwsHeader.with(MacAlgorithm.HS256).build()
        val claims = JwtClaimsSet.builder()
            .issuer(ISSUER)
            .subject(userId.toString())
            .claim("email", user.email)
            .issuedAt(issuedAt)
            .expiresAt(expiresAt)
            .build()

        val tokenValue = encoder().encode(JwtEncoderParameters.from(header, claims)).tokenValue
        return IssuedAccessToken(
            token = tokenValue,
            expiresInSeconds = ACCESS_TOKEN_TTL.seconds,
        )
    }

    fun decode(token: String): Jwt = decoder().decode(token)

    private fun encoder(): JwtEncoder = NimbusJwtEncoder(ImmutableSecret<SecurityContext>(secretKey()))

    private fun decoder(): JwtDecoder =
        NimbusJwtDecoder.withSecretKey(secretKey())
            .macAlgorithm(MacAlgorithm.HS256)
            .build()
            .apply {
                val timestampValidator = JwtTimestampValidator().apply { setClock(clock) }
                setJwtValidator(
                    DelegatingOAuth2TokenValidator(
                        timestampValidator,
                        JwtIssuerValidator(ISSUER),
                    ),
                )
            }

    private fun secretKey(): SecretKeySpec {
        val bytes = properties.jwt.secret.toByteArray(StandardCharsets.UTF_8)
        check(bytes.size >= MIN_SECRET_BYTES) {
            "JWT_SECRET tem de estar configurado com pelo menos $MIN_SECRET_BYTES bytes para HS256."
        }
        return SecretKeySpec(bytes, "HmacSHA256")
    }

    data class IssuedAccessToken(
        val token: String,
        val expiresInSeconds: Long,
    )

    companion object {
        const val ISSUER = "flowtask"
        const val MIN_SECRET_BYTES = 32
        val ACCESS_TOKEN_TTL: Duration = Duration.ofMinutes(15)
    }
}
