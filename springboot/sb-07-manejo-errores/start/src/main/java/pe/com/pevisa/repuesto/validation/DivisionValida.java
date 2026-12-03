package pe.com.pevisa.repuesto.validation;

/**
 * TODO 7: Restricción propia de Bean Validation.
 *   - @interface con @Constraint(validatedBy = DivisionValidaValidator.class), @Target({FIELD, PARAMETER}),
 *     @Retention(RUNTIME) y los tres atributos obligatorios: message(), groups(), payload().
 *   - Crear DivisionValidaValidator (ConstraintValidator<DivisionValida, String>):
 *       null o en blanco -> true (de eso se encarga @NotBlank: un campo, un mensaje)
 *       división válida  -> true
 *       otro valor       -> false, con un mensaje que liste las divisiones permitidas
 *                           (context.disableDefaultConstraintViolation() + buildConstraintViolationWithTemplate)
 *   - Aplicarla en RepuestoRequest.division.
 */
public @interface DivisionValida {
}
