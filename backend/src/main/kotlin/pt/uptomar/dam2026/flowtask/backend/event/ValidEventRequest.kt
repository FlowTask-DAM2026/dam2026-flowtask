package pt.uptomar.dam2026.flowtask.backend.event

import jakarta.validation.Constraint
import jakarta.validation.ConstraintValidator
import jakarta.validation.ConstraintValidatorContext
import jakarta.validation.Payload
import kotlin.reflect.KClass

/**
 * Regras de um [EventRequest] que dependem de mais do que um campo (ADR-0010). É uma anotação do
 * Bean Validation, como `@Size`, para estes erros saírem na mesma resposta que os dos outros
 * campos.
 *
 * Referência: https://jakarta.ee/specifications/bean-validation/3.1/jakarta-validation-spec-3.1#constraintsdefinitionimplementation
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
@Constraint(validatedBy = [EventRequestValidator::class])
annotation class ValidEventRequest(
    // Os três parâmetros que o Bean Validation exige em qualquer anotação; as mensagens usadas
    // são as do validador, uma por campo.
    val message: String = "O evento não é válido.",
    val groups: Array<KClass<*>> = [],
    val payload: Array<KClass<out Payload>> = [],
)

/** Verifica as regras do [ValidEventRequest] e associa cada erro ao campo a corrigir. */
class EventRequestValidator : ConstraintValidator<ValidEventRequest, EventRequest> {

    override fun isValid(request: EventRequest, context: ConstraintValidatorContext): Boolean {
        val errors = buildMap {
            if (request.titleOrDefault() == null) put("titulo", "O título é obrigatório.")
            // Sem hora de início não há o que comparar; essa falta já é assinalada pelo @NotNull.
            val start = request.horaInicio
            if (start != null && request.endTimeOrDefault(start) <= start) {
                put("horaFim", "A hora de fim tem de ser posterior à hora de início.")
            }
        }
        // Troca o erro geral da anotação por um erro em cada campo.
        context.disableDefaultConstraintViolation()
        errors.forEach { (field, message) ->
            context.buildConstraintViolationWithTemplate(message).addPropertyNode(field).addConstraintViolation()
        }
        return errors.isEmpty()
    }
}
