package pe.com.pevisa.repuesto.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import pe.com.pevisa.repuesto.validation.DivisionValida;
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
@Data
@Schema(description = "Datos de un repuesto para crearlo o reemplazarlo completo")
public class RepuestoRequest {

    @NotBlank(message = "El código es obligatorio")
    @Size(max = 50, message = "El código no puede superar 50 caracteres")
    @Schema(description = "Código interno PEVISA, único en el catálogo", example = "EMP-TOYOTA-001")
    private String codigo;

    @NotBlank(message = "La descripción es obligatoria")
    @Size(max = 200, message = "La descripción no puede superar 200 caracteres")
    @Schema(description = "Descripción comercial", example = "Empaquetadura de motor Toyota Corolla 1.8L")
    private String descripcion;

    @NotBlank(message = "La división es obligatoria")
    @DivisionValida
    @Schema(description = "División comercial. Se valida contra la lista permitida; cualquier otro valor responde 400.",
            allowableValues = {"EMPAQUETADURAS", "BOSCH", "BATERIAS", "DENSO", "CONTINENTAL"},
            example = "EMPAQUETADURAS")
    private String division;

    @NotBlank(message = "La marca es obligatoria")
    @Size(max = 100, message = "La marca no puede superar 100 caracteres")
    @Schema(description = "Marca del fabricante", example = "Toyota")
    private String marca;

    @NotNull(message = "El precio es obligatorio")
    @DecimalMin(value = "0.01", message = "El precio debe ser mayor a cero")
    @Schema(description = "Precio unitario en soles", example = "185.00")
    private BigDecimal precio;

    @NotNull(message = "El stock es obligatorio")
    @Min(value = 0, message = "El stock no puede ser negativo")
    @Schema(description = "Unidades disponibles", example = "42")
    private Integer stock;

    @Schema(description = "Solo para PUT. Versión que el cliente leyó. Si se envía y ya no es la vigente, responde 409 CONFLICTO_VERSION. "
            + "Si se omite, no se verifica (el último en guardar gana).", example = "3", nullable = true)
    private Long version;
}
