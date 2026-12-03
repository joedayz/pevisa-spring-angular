package pe.com.pevisa.repuesto.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * CAMBIO en SB-05: @NoArgsConstructor y @AllArgsConstructor.
 *
 * Este DTO ahora se guarda en Redis como JSON y se lee de vuelta.
 * Para reconstruir el objeto, Jackson necesita un constructor sin argumentos
 * y setters (los da @Data). Con solo @Builder, el único constructor es el
 * de todos los campos y la lectura desde Redis falla.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Repuesto del catálogo")
public class RepuestoResponse {
    @Schema(example = "7")
    private Long id;
    @Schema(example = "EMP-TOYOTA-001")
    private String codigo;
    @Schema(example = "Empaquetadura de motor Toyota Corolla 1.8L")
    private String descripcion;
    @Schema(example = "EMPAQUETADURAS")
    private String division;
    @Schema(example = "Toyota")
    private String marca;
    @Schema(description = "Precio unitario en soles", example = "185.00")
    private BigDecimal precio;
    @Schema(example = "42")
    private Integer stock;
    @Schema(description = "Calculado a partir del stock: 0 AGOTADO, menos de 10 BAJO, menos de 50 NORMAL, el resto ALTO",
            allowableValues = {"AGOTADO", "BAJO", "NORMAL", "ALTO"}, example = "NORMAL")
    private String estadoStock;

    @Schema(description = "Versión del registro. Envíela de vuelta en el PUT para detectar si otra persona lo modificó entre tanto.",
            example = "3")
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @Schema(description = "Usuario que creó el repuesto (SB-10)", example = "ana.almacen")
    private String createdBy;

    @Schema(description = "Usuario del último cambio (SB-10)", example = "ana.almacen")
    private String updatedBy;
}
