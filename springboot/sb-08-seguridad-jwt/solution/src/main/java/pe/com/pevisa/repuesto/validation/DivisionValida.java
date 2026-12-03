package pe.com.pevisa.repuesto.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Restricción propia de Bean Validation: el valor debe ser una de las divisiones
 * de {@link pe.com.pevisa.repuesto.model.Division}.
 *
 * Se usa igual que @NotBlank o @Size. Los valores null o en blanco se consideran
 * válidos aquí: de esos se encarga @NotBlank. Así un campo vacío produce un solo
 * mensaje y no dos.
 */
@Documented
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = DivisionValidaValidator.class)
public @interface DivisionValida {

    String message() default "debe ser una división válida";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
