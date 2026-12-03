package pe.com.pevisa.repuesto.validation;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import pe.com.pevisa.repuesto.dto.RepuestoRequest;
import pe.com.pevisa.repuesto.model.Division;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Prueba la restricción propia @DivisionValida usando el validador real de Bean Validation, sin Spring. */
class DivisionValidaTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private RepuestoRequest conDivision(String division) {
        RepuestoRequest r = new RepuestoRequest();
        r.setCodigo("A-1"); r.setDescripcion("d"); r.setMarca("m");
        r.setPrecio(new BigDecimal("1.00")); r.setStock(1);
        r.setDivision(division);
        return r;
    }

    private Set<ConstraintViolation<RepuestoRequest>> violacionesDeDivision(String division) {
        return validator.validateProperty(conDivision(division), "division");
    }

    @ParameterizedTest(name = "{0} es válida")
    @ValueSource(strings = {"EMPAQUETADURAS", "BOSCH", "BATERIAS", "DENSO", "CONTINENTAL"})
    @DisplayName("Cada división del catálogo pasa la validación")
    void divisionesValidas(String division) {
        assertThat(violacionesDeDivision(division)).isEmpty();
    }

    @ParameterizedTest(name = "\"{0}\" se rechaza")
    @ValueSource(strings = {"bosch", "Bosch", "ZZZ", "BOSCH ", "NINGUNA"})
    @DisplayName("Cualquier otro valor se rechaza, incluidas las minúsculas (la CHECK de la BD es exacta)")
    void divisionesInvalidas(String division) {
        assertThat(violacionesDeDivision(division)).hasSize(1);
    }

    @Test
    @DisplayName("El mensaje lista todas las divisiones válidas, tomadas del enum")
    void mensajeListaLasValidas() {
        String mensaje = violacionesDeDivision("ZZZ").iterator().next().getMessage();

        Arrays.stream(Division.values()).forEach(d -> assertThat(mensaje).contains(d.name()));
        assertThat(mensaje).startsWith("debe ser una de:");
    }

    @ParameterizedTest(name = "\"{0}\" no genera el mensaje de @DivisionValida")
    @ValueSource(strings = {"", "   "})
    @DisplayName("Vacío o en blanco lo reporta solo @NotBlank: un campo, un mensaje")
    void blancoLoReportaNotBlank(String blanco) {
        Set<ConstraintViolation<RepuestoRequest>> v = violacionesDeDivision(blanco);

        assertThat(v).hasSize(1);
        assertThat(v.iterator().next().getMessage()).isEqualTo("La división es obligatoria");
    }

    @Test
    @DisplayName("null lo reporta solo @NotBlank")
    void nullLoReportaNotBlank() {
        Set<ConstraintViolation<RepuestoRequest>> v = violacionesDeDivision(null);

        assertThat(v).hasSize(1);
        assertThat(v.iterator().next().getMessage()).isEqualTo("La división es obligatoria");
    }
}
