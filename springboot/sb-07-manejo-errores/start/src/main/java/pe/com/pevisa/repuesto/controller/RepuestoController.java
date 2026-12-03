package pe.com.pevisa.repuesto.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pe.com.pevisa.repuesto.docs.RespuestaNoEncontrado;
import pe.com.pevisa.repuesto.docs.RespuestaValidacion;
import pe.com.pevisa.repuesto.dto.PageResponse;
import pe.com.pevisa.repuesto.dto.RepuestoRequest;
import pe.com.pevisa.repuesto.dto.RepuestoResponse;
import pe.com.pevisa.repuesto.service.RepuestoService;

import java.util.List;

/**
 * SB-06: solo se agregan anotaciones de documentación. La lógica de cada
 * endpoint no cambia.
 *
 * Regla: se documentan únicamente las respuestas que la API realmente
 * produce hoy. Un contrato que promete un 409 que el servidor no devuelve
 * es peor que no documentarlo (los errores de BD se tratan en SB-07).
 */
/**
 * TODO 15: Validar los parámetros de consulta de /paginado, /stock-bajo y /buscar con @Min, @Max,
 *          @Pattern (lista cerrada para ordenarPor) y @NotBlank. No agregar @Validated a la clase:
 *          Spring 6.1+ valida los parámetros solo y lanza HandlerMethodValidationException.
 *          Documentar el 400 con @RespuestaValidacion y, como esos métodos ya declaran un
 *          @ApiResponse, declarar también el 200.
 *          Pregunta: ¿por qué ordenarPor necesita una lista cerrada?
 * TODO 16: Agregar @RespuestaConflicto a POST y PUT.
 */
@RestController
@RequestMapping("/api/v1/repuestos")
@RequiredArgsConstructor
@Tag(name = "Repuestos", description = "Catálogo de repuestos PEVISA (Postgres, con caché en Redis)")
public class RepuestoController {

    private final RepuestoService servicio;

    @Operation(summary = "Listar repuestos",
            description = "Sin parámetros devuelve todo el catálogo. Con `division` filtra por división sin distinguir mayúsculas. "
                    + "Para listados grandes usar /paginado.")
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
    @GetMapping("/paginado")
    public PageResponse<RepuestoResponse> listarPaginado(
            @Parameter(description = "Número de página, empezando en 0") @RequestParam(defaultValue = "0") int pagina,
            @Parameter(description = "Elementos por página") @RequestParam(defaultValue = "10") int tamano,
            @Parameter(description = "Campo de ordenamiento", example = "precio") @RequestParam(defaultValue = "codigo") String ordenarPor) {
        return servicio.listarPaginado(pagina, tamano, ordenarPor);
    }

    @Operation(summary = "Repuestos con stock bajo",
            description = "Repuestos con stock menor al umbral, del más bajo al más alto. No usa caché: el stock cambia con cada venta.")
    @GetMapping("/stock-bajo")
    public List<RepuestoResponse> stockBajo(
            @Parameter(description = "Se listan los repuestos con stock menor a este valor") @RequestParam(defaultValue = "10") int umbral) {
        return servicio.buscarConStockBajo(umbral);
    }

    @Operation(summary = "Buscar por descripción", description = "Búsqueda por texto contenido en la descripción, sin distinguir mayúsculas.")
    @GetMapping("/buscar")
    public List<RepuestoResponse> buscar(
            @Parameter(description = "Texto a buscar", example = "toyota") @RequestParam String q) {
        return servicio.buscar(q);
    }

    @Operation(summary = "Obtener un repuesto por id")
    @ApiResponse(responseCode = "200", description = "El repuesto")
    @RespuestaNoEncontrado
    @GetMapping("/{id}")
    public RepuestoResponse buscarPorId(@Parameter(description = "Id del repuesto", example = "7") @PathVariable Long id) {
        return servicio.buscarPorId(id);
    }

    @Operation(summary = "Crear un repuesto")
    @ApiResponse(responseCode = "201", description = "Repuesto creado")
    @RespuestaValidacion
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
    @PutMapping("/{id}")
    public RepuestoResponse actualizar(
            @Parameter(description = "Id del repuesto", example = "7") @PathVariable Long id,
            @Valid @RequestBody RepuestoRequest request) {
        return servicio.actualizar(id, request);
    }

    @Operation(summary = "Eliminar un repuesto")
    @ApiResponse(responseCode = "204", description = "Eliminado, sin cuerpo")
    @RespuestaNoEncontrado
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@Parameter(description = "Id del repuesto", example = "7") @PathVariable Long id) {
        servicio.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
