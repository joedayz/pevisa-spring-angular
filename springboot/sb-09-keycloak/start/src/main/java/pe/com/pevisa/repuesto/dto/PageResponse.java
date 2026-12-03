package pe.com.pevisa.repuesto.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * Wrapper de paginación para las respuestas del API.
 *
 * Spring Data devuelve Page<T> que incluye metadata útil.
 * Este DTO la expone al cliente de forma limpia sin acoplar
 * la respuesta a las clases internas de Spring.
 *
 * Respuesta JSON:
 * {
 *   "contenido": [...],
 *   "paginaActual": 0,
 *   "totalPaginas": 5,
 *   "totalElementos": 48,
 *   "tamanioPagina": 10,
 *   "ultima": false
 * }
 */
@Data
@Builder
@Schema(description = "Una página de resultados con su información de paginación")
public class PageResponse<T> {

    @Schema(description = "Elementos de la página actual")
    private List<T> contenido;
    @Schema(description = "Número de página, empezando en 0", example = "0")
    private int paginaActual;
    @Schema(example = "5")
    private int totalPaginas;
    @Schema(description = "Total de elementos en todas las páginas", example = "48")
    private long totalElementos;
    @Schema(description = "Tamaño de página solicitado", example = "10")
    private int tamanioPagina;
    @Schema(description = "true si no hay más páginas")
    private boolean ultima;
}
