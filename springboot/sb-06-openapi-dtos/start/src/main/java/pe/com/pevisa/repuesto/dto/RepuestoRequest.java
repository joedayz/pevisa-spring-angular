package pe.com.pevisa.repuesto.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;

/**
 * TODO 9: Documentar el contrato con @Schema (description y example) en la clase y en cada campo.
 *         No hace falta repetir lo que ya dicen @NotBlank, @Size, @DecimalMin y @Min:
 *         springdoc los convierte en required, maxLength y minimum.
 *         Verificar después en /v3/api-docs cuáles campos salen como required.
 */
@Data
public class RepuestoRequest {

    @NotBlank(message = "El código es obligatorio")
    @Size(max = 50)
    private String codigo;

    @NotBlank(message = "La descripción es obligatoria")
    @Size(max = 200)
    private String descripcion;

    @NotBlank(message = "La división es obligatoria")
    private String division;

    /** Nuevo en SB-04 */
    @NotBlank(message = "La marca es obligatoria")
    @Size(max = 100)
    private String marca;

    @NotNull(message = "El precio es obligatorio")
    @DecimalMin(value = "0.01")
    private BigDecimal precio;

    @NotNull(message = "El stock es obligatorio")
    @Min(0)
    private Integer stock;
}
