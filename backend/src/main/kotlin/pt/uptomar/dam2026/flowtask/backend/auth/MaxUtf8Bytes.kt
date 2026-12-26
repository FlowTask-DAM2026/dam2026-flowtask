package pt.uptomar.dam2026.flowtask.backend.auth

import jakarta.validation.Constraint
import jakarta.validation.ConstraintValidator
import jakarta.validation.ConstraintValidatorContext
import jakarta.validation.Payload
import kotlin.reflect.KClass

/**
 * Limita o tamanho de um texto em bytes UTF-8. O `@Size` conta caracteres, mas o BCrypt só aceita
 * 72 bytes e recusa o resto com uma exceção: "ã" ocupa 2 bytes e um emoji 4 ou mais.
 */
@Target(AnnotationTarget.FIELD, AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
@Constraint(validatedBy = [MaxUtf8BytesValidator::class])
annotation class MaxUtf8Bytes(
    val value: Int,
    // Os três parâmetros que o Bean Validation exige em qualquer anotação.
    val message: String = "O texto é demasiado longo.",
    val groups: Array<KClass<*>> = [],
    val payload: Array<KClass<out Payload>> = [],
)

/** Verifica o [MaxUtf8Bytes]. Um valor em falta é válido; essa falta cabe ao `@NotBlank`. */
class MaxUtf8BytesValidator : ConstraintValidator<MaxUtf8Bytes, String> {

    private var max = 0

    override fun initialize(annotation: MaxUtf8Bytes) {
        max = annotation.value
    }

    override fun isValid(text: String?, context: ConstraintValidatorContext): Boolean =
        text == null || text.toByteArray(Charsets.UTF_8).size <= max
}
