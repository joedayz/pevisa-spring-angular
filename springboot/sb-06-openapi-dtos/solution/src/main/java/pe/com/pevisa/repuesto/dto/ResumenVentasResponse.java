package pe.com.pevisa.repuesto.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Resultado del procedimiento almacenado resumen_ventas_repuesto().
 * No mapea a ninguna tabla: es el resultado de una función de BD.
 *
 * SB-05: se cachea en Redis, por eso lleva constructor sin argumentos.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Ventas entregadas de un repuesto. Si no hay pedidos entregados, totalUnidades y numPedidos son 0 y totalIngresos es null.")
public class ResumenVentasResponse {
    private String codigoRepuesto;
    private Long totalUnidades;
    private BigDecimal totalIngresos;
    private Long numPedidos;
}
