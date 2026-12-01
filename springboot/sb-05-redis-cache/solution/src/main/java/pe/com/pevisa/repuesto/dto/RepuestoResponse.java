package pe.com.pevisa.repuesto.dto;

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
public class RepuestoResponse {
    private Long id;
    private String codigo;
    private String descripcion;
    private String division;
    private String marca;
    private BigDecimal precio;
    private Integer stock;
    private String estadoStock;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
