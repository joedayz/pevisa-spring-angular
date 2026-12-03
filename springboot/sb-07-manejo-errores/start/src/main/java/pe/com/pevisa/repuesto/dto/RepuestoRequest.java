package pe.com.pevisa.repuesto.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;

/**
 * Cuerpo de POST y PUT /api/v1/repuestos.
 *
 * Springdoc lee dos fuentes para construir el contrato de este DTO:
 *   - Bean Validation: @NotBlank/@NotNull marcan el campo como "required";
 *     @Size(max) aparece como maxLength; @DecimalMin y @Min como minimum.
 *     Una sola declaración valida la entrada Y documenta el contrato.
 *   - @Schema: lo que el código no puede decir (descripción, ejemplo).
 */
/**
 * TODO 14: (a) Aplicar @DivisionValida a division y actualizar su @Schema con allowableValues.
 *          (b) Agregar un campo opcional Long version (con @Schema que explique que es solo para PUT).
 *          (c) Poner message en español a @Size, @DecimalMin y @Min. Antes de hacerlo, enviar
 *              precio -1 y leer el mensaje que devuelve la API. ¿En qué idioma está y por qué?
 *          Recordar en RepuestoMapper: version se ignora en toEntity y actualizarEntidad.
 */
@Data
@Schema(description = "Datos de un repuesto para crearlo o reemplazarlo completo")
public class RepuestoRequest {

    @NotBlank(message = "El código es obligatorio")
    @Size(max = 50)
    @Schema(description = "Código interno PEVISA, único en el catálogo", example = "EMP-TOYOTA-001")
    private String codigo;

    @NotBlank(message = "La descripción es obligatoria")
    @Size(max = 200)
    @Schema(description = "Descripción comercial", example = "Empaquetadura de motor Toyota Corolla 1.8L")
    private String descripcion;

    @NotBlank(message = "La división es obligatoria")
    @Schema(description = "División comercial. La base de datos solo acepta EMPAQUETADURAS, BOSCH, BATERIAS, DENSO y CONTINENTAL.",
            example = "EMPAQUETADURAS")
    private String division;

    @NotBlank(message = "La marca es obligatoria")
    @Size(max = 100)
    @Schema(description = "Marca del fabricante", example = "Toyota")
    private String marca;

    @NotNull(message = "El precio es obligatorio")
    @DecimalMin(value = "0.01")
    @Schema(description = "Precio unitario en soles", example = "185.00")
    private BigDecimal precio;

    @NotNull(message = "El stock es obligatorio")
    @Min(0)
    @Schema(description = "Unidades disponibles", example = "42")
    private Integer stock;
}
