package pe.com.pevisa.repuesto.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * TODO 9: Este DTO se guardará en Redis como JSON. Agregar @NoArgsConstructor
 *         y @AllArgsConstructor.
 *         Pregunta: ¿qué falla si solo tiene @Builder? ¿en la escritura o en la lectura?
 */
@Data
@Builder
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
