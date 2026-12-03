package pe.com.pevisa.repuesto.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import pe.com.pevisa.repuesto.docs.RespuestaNoEncontrado;
import pe.com.pevisa.repuesto.dto.PedidoResponse;
import pe.com.pevisa.repuesto.dto.ResumenVentasResponse;
import pe.com.pevisa.repuesto.seguridad.PuedeVerPedidos;
import pe.com.pevisa.repuesto.service.PedidoService;

import java.util.List;

/**
 * Endpoints del datasource legado. Solo lectura: esta aplicación no escribe en el ERP.
 * SB-06: solo se agregan anotaciones de documentación.
 */
@PuedeVerPedidos
@RestController
@RequestMapping("/api/v1/pedidos")
@RequiredArgsConstructor
@Tag(name = "Pedidos", description = "Historial de pedidos de distribuidores (ERP legado, solo lectura)")
public class PedidoController {

    private final PedidoService servicio;

    @Operation(summary = "Listar todos los pedidos", description = "Ordenados del más reciente al más antiguo.")
    @GetMapping
    public List<PedidoResponse> listar() {
        return servicio.listarTodos();
    }

    @Operation(summary = "Obtener un pedido por su número")
    @ApiResponse(responseCode = "200", description = "El pedido")
    @RespuestaNoEncontrado
    @GetMapping("/{numeroPedido}")
    public PedidoResponse buscarPorNumero(
            @Parameter(description = "Número de pedido", example = "PED-2024-0001") @PathVariable String numeroPedido) {
        return servicio.buscarPorNumero(numeroPedido);
    }

    @Operation(summary = "Filtrar pedidos por estado")
    @GetMapping(params = "estado")
    public List<PedidoResponse> porEstado(
            @Parameter(description = "Estado tal como lo registra el ERP", example = "PENDIENTE") @RequestParam String estado) {
        return servicio.buscarPorEstado(estado);
    }

    @Operation(summary = "Historial de pedidos de un repuesto")
    @GetMapping("/repuesto/{codigo}")
    public List<PedidoResponse> porRepuesto(
            @Parameter(description = "Código del repuesto", example = "EMP-TOYOTA-001") @PathVariable String codigo) {
        return servicio.buscarPorRepuesto(codigo);
    }

    @Operation(summary = "Resumen de ventas de un repuesto",
            description = "Ejecuta una función de la base del ERP sobre los pedidos entregados. Se cachea 30 minutos en Redis.")
    @GetMapping("/repuesto/{codigo}/resumen")
    public ResumenVentasResponse resumenVentas(
            @Parameter(description = "Código del repuesto", example = "EMP-TOYOTA-001") @PathVariable String codigo) {
        return servicio.obtenerResumenVentas(codigo);
    }
}
