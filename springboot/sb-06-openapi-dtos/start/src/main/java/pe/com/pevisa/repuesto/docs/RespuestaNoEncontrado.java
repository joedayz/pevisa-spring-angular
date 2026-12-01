package pe.com.pevisa.repuesto.docs;

/**
 * TODO 11: Convertir esto en una anotación compuesta (@interface) para el 404:
 *   - @Target(ElementType.METHOD) y @Retention(RetentionPolicy.RUNTIME)
 *   - @ApiResponse(responseCode = "404", content = @Content(mediaType = "application/problem+json",
 *                  schema = @Schema(implementation = ProblemDetail.class)))
 *   Crear igual RespuestaValidacion para el 400.
 *
 *   Úsala en los endpoints /{id} de RepuestoController y en PedidoController.buscarPorNumero.
 *
 * TODO 12 (la trampa): después de agregar la anotación, abrir /v3/api-docs y revisar
 *   GET /api/v1/repuestos/{id}. ¿Qué respuestas aparecen? ¿Falta alguna?
 *   Corregirlo declarando el @ApiResponse 200 en ese método, y en los demás que lo necesiten.
 */
public class RespuestaNoEncontrado {
}
