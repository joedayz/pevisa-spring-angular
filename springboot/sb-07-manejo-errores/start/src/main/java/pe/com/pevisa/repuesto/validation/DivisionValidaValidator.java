package pe.com.pevisa.repuesto.validation;


import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import pe.com.pevisa.repuesto.model.Division;

import java.util.Arrays;
import java.util.stream.Collectors;

public class DivisionValidaValidator implements ConstraintValidator<DivisionValida, String> {


    private static final String PERMITIDAS =
            Arrays.stream(Division.values()).map(Enum::name).collect(Collectors.joining(", "));

    @Override
    public boolean isValid(String valor, ConstraintValidatorContext context) {
        if (valor == null || valor.isBlank()) {
            return true; // lo reporta @NotBlank
        }
        if (Division.esValida(valor)) {
            return true;
        }
        // Reemplaza el mensaje por defecto por uno que lista los valores válidos.
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate("debe ser una de: " + PERMITIDAS)
                .addConstraintViolation();
        return false;
    }
}
