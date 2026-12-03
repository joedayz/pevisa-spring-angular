package pe.com.pevisa.repuesto.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pe.com.pevisa.repuesto.docs.RespuestaConflicto;
import pe.com.pevisa.repuesto.docs.RespuestaNoEncontrado;
import pe.com.pevisa.repuesto.docs.RespuestaValidacion;
import pe.com.pevisa.repuesto.dto.PageResponse;
import pe.com.pevisa.repuesto.dto.RepuestoRequest;
import pe.com.pevisa.repuesto.dto.RepuestoResponse;
import pe.com.pevisa.repuesto.seguridad.PuedeLeerCatalogo;
import pe.com.pevisa.repuesto.seguridad.PuedeModificarCatalogo;
import pe.com.pevisa.repuesto.dto.CambioRepuestoResponse;
import pe.com.pevisa.repuesto.seguridad.PuedeVerAuditoria;
import pe.com.pevisa.repuesto.service.HistorialService;
import pe.com.pevisa.repuesto.service.RepuestoService;

import java.util.List;

/**
 * SB-06: solo se agregan anotaciones de documentación. La lógica de cada
 * endpoint no cambia.
 *
 * Regla: se documentan únicamente las respuestas que la API realmente produce.
 * Desde SB-07 el 400 y el 409 existen de verdad (GlobalExceptionHandlerTest lo
 * comprueba), por eso ya se documentan.
 */
@RestController
@RequestMapping("/api/v1/repuestos")
@RequiredArgsConstructor
@Tag(name = "Repuestos", description = "Catálogo de repuestos PEVISA (Postgres, con caché en Redis)")
public class RepuestoController {

    private final RepuestoService servicio;
    private final HistorialService historialService;

    @Operation(summary = "Listar repuestos",
            description = "Sin parámetros devuelve todo el catálogo. Con `division` filtra por división sin distinguir mayúsculas. "
                    + "Para listados grandes usar /paginado.")
    @PuedeLeerCatalogo
    @GetMapping
    public List<RepuestoResponse> listar(
            @Parameter(description = "División comercial", example = "BOSCH")
            @RequestParam(required = false) String division) {
        if (division != null && !division.isBlank()) {
            return servicio.buscarPorDivision(division);
        }
        return servicio.listar();
    }

    @Operation(summary = "Listar repuestos paginados",
            description = "Siempre paginar en producción: un listado sin límite sobre un catálogo grande no escala.")
    @ApiResponse(responseCode = "200", description = "Una página de repuestos")
    @RespuestaValidacion
    @PuedeLeerCatalogo
    @GetMapping("/paginado")
    public PageResponse<RepuestoResponse> listarPaginado(
            @Parameter(description = "Número de página, empezando en 0")
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "debe ser mayor o igual a 0") int pagina,
            @Parameter(description = "Elementos por página (máximo 100)")
            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "debe ser al menos 1")
            @Max(value = 100, message = "no puede superar 100") int tamano,
            // Lista cerrada: un nombre libre llega a Sort.by() y revienta con un error de Spring Data.
            @Parameter(description = "Campo de ordenamiento", example = "precio")
            @RequestParam(defaultValue = "codigo")
            @Pattern(regexp = "codigo|descripcion|division|marca|precio|stock|createdAt|updatedAt",
                    message = "debe ser uno de: codigo, descripcion, division, marca, precio, stock, createdAt, updatedAt") String ordenarPor) {
        return servicio.listarPaginado(pagina, tamano, ordenarPor);
    }

    @Operation(summary = "Repuestos con stock bajo",
            description = "Repuestos con stock menor al umbral, del más bajo al más alto. No usa caché: el stock cambia con cada venta.")
    @ApiResponse(responseCode = "200", description = "Repuestos con stock bajo, del más bajo al más alto")
    @RespuestaValidacion
    @PuedeLeerCatalogo
    @GetMapping("/stock-bajo")
    public List<RepuestoResponse> stockBajo(
            @Parameter(description = "Se listan los repuestos con stock menor a este valor")
            @RequestParam(defaultValue = "10")
            @Min(value = 0, message = "no puede ser negativo") int umbral) {
        return servicio.buscarConStockBajo(umbral);
    }

    @Operation(summary = "Buscar por descripción", description = "Búsqueda por texto contenido en la descripción, sin distinguir mayúsculas.")
    @ApiResponse(responseCode = "200", description = "Repuestos cuya descripción contiene el texto")
    @RespuestaValidacion
    @PuedeLeerCatalogo
    @GetMapping("/buscar")
    public List<RepuestoResponse> buscar(
            @Parameter(description = "Texto a buscar", example = "toyota")
            @RequestParam
            @NotBlank(message = "es obligatorio")
            @Size(max = 100, message = "no puede superar 100 caracteres") String q) {
        return servicio.buscar(q);
    }

    @Operation(summary = "Obtener un repuesto por id")
    @ApiResponse(responseCode = "200", description = "El repuesto")
    @RespuestaNoEncontrado
    @PuedeLeerCatalogo
    @GetMapping("/{id}")
    public RepuestoResponse buscarPorId(@Parameter(description = "Id del repuesto", example = "7") @PathVariable Long id) {
        return servicio.buscarPorId(id);
    }

    @Operation(summary = "Historial de cambios de un repuesto",
            description = "Cada versión con quién la hizo, cuándo y qué campos cambiaron. Incluye la baja si el repuesto fue eliminado. "
                    + "Los repuestos creados antes de la auditoría (V8) no tienen historial hasta su primer cambio.")
    @ApiResponse(responseCode = "200", description = "Las versiones, de la más antigua a la más reciente")
    @RespuestaNoEncontrado
    @PuedeVerAuditoria
    @GetMapping("/{id}/historial")
    public List<CambioRepuestoResponse> historial(
            @Parameter(description = "Id del repuesto", example = "7") @PathVariable Long id) {
        return historialService.historial(id);
    }

    @Operation(summary = "Crear un repuesto")
    @ApiResponse(responseCode = "201", description = "Repuesto creado")
    @RespuestaValidacion
    @RespuestaConflicto
    @PuedeModificarCatalogo
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RepuestoResponse crear(@Valid @RequestBody RepuestoRequest request) {
        return servicio.crear(request);
    }

    @Operation(summary = "Reemplazar un repuesto",
            description = "Reemplazo completo: todos los campos son obligatorios. Invalida la caché del repuesto y de las listas por división.")
    @ApiResponse(responseCode = "200", description = "El repuesto actualizado")
    @RespuestaValidacion
    @RespuestaNoEncontrado
    @RespuestaConflicto
    @PuedeModificarCatalogo
    @PutMapping("/{id}")
    public RepuestoResponse actualizar(
            @Parameter(description = "Id del repuesto", example = "7") @PathVariable Long id,
            @Valid @RequestBody RepuestoRequest request) {
        return servicio.actualizar(id, request);
    }

    @Operation(summary = "Eliminar un repuesto")
    @ApiResponse(responseCode = "204", description = "Eliminado, sin cuerpo")
    @RespuestaNoEncontrado
    @PuedeModificarCatalogo
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@Parameter(description = "Id del repuesto", example = "7") @PathVariable Long id) {
        servicio.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
