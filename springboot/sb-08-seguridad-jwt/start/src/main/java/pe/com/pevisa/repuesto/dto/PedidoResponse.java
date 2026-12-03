package pe.com.pevisa.repuesto.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@Schema(description = "Pedido de un distribuidor, leído del ERP legado")
public class PedidoResponse {
    private Long id;
    @Schema(example = "PED-2024-0001")
    private String numeroPedido;
    @Schema(example = "EMP-TOYOTA-001")
    private String codigoRepuesto;
    private String distribuidor;
    private Integer cantidad;
    private BigDecimal precioUnitario;
    private BigDecimal total;
    @Schema(description = "Estado en el ERP legado", example = "ENTREGADO")
    private String estado;
    private LocalDateTime fechaPedido;
}
