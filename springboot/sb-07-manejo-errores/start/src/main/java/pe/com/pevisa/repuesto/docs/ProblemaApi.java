package pe.com.pevisa.repuesto.docs;

/**
 * TODO 8: Un record SOLO para documentar el cuerpo de error en OpenAPI (no se usa en ejecución).
 *   Campos: type, title, status (int), detail, instance, codigo (CodigoError, obligatorio),
 *   errorId (solo en 500) y errores (List<ErrorCampo>, solo en validación), cada uno con @Schema.
 *   Con @Schema(name = "Problema").
 *
 *   Pregunta: ProblemDetail ya existe en Spring. ¿Por qué no lo usamos en @Schema(implementation = ...)?
 *   Pista: abrir /v3/api-docs y mirar qué propiedades ve springdoc en ProblemDetail.
 *
 *   Después, cambiar RespuestaNoEncontrado y RespuestaValidacion para que usen ProblemaApi.
 */
public class ProblemaApi {
}
