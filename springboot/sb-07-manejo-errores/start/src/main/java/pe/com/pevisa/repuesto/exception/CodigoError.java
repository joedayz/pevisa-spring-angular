package pe.com.pevisa.repuesto.exception;

import org.springframework.http.HttpStatus;

/**
 * TODO 1: Catálogo de errores. Completar el enum con los códigos que faltan, cada uno con
 *         (HttpStatus, título, slug de la URI "type"):
 *
 *   Negocio:    CODIGO_DUPLICADO (409), CONFLICTO_VERSION (409), CONFLICTO_DATOS (409)
 *   Solicitud:  SOLICITUD_ILEGIBLE (400), PARAMETRO_INVALIDO (400), SOLICITUD_INVALIDA (400)
 *   Protocolo:  RECURSO_NO_ENCONTRADO (404), METODO_NO_PERMITIDO (405),
 *               TIPO_CONTENIDO_NO_SOPORTADO (415)
 *
 *   Y un método estático porStatus(HttpStatusCode) que devuelva un código por defecto
 *   para los errores que Spring MVC genera solo (404, 405, 415, 5xx y el resto de 4xx).
 *
 *   Pregunta: el status 409 sirve para dos errores distintos. ¿Por qué no basta con el
 *   status para que Angular decida qué hacer?
 */
public enum CodigoError {

    REPUESTO_NO_ENCONTRADO(HttpStatus.NOT_FOUND, "Repuesto no encontrado", "repuesto-no-encontrado"),
    PEDIDO_NO_ENCONTRADO(HttpStatus.NOT_FOUND, "Pedido no encontrado", "pedido-no-encontrado"),
    VALIDACION_FALLIDA(HttpStatus.BAD_REQUEST, "Error de validación", "validacion"),
    ERROR_INTERNO(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno", "error-interno");

    private final HttpStatus status;
    private final String titulo;
    private final String slug;

    CodigoError(HttpStatus status, String titulo, String slug) {
        this.status = status;
        this.titulo = titulo;
        this.slug = slug;
    }

    public HttpStatus status() { return status; }
    public String titulo() { return titulo; }
    public String slug() { return slug; }
}
