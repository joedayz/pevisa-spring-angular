package pe.com.pevisa.repuesto.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

/**
 * Catálogo de errores que la API puede devolver.
 *
 * ¿POR QUÉ UN CÓDIGO PROPIO SI YA HAY UN STATUS HTTP?
 *   El status dice la categoría (404, 409), no la causa. Dos errores distintos
 *   comparten el 409: "código duplicado" y "otra persona modificó el repuesto".
 *   Angular necesita distinguirlos para decidir qué hacer (marcar el campo
 *   código, o recargar el formulario). Leer el texto del mensaje para eso es
 *   frágil: cambia con el idioma y con cada corrección de redacción.
 *   El `codigo` es el contrato estable; el `detail` es solo para personas.
 *
 * Cada valor se publica en el documento OpenAPI como enum, así que el cliente
 * generado para Angular lo recibe como un tipo con valores conocidos.
 */
public enum CodigoError {

    // ── Errores de negocio: esperados, el cliente puede corregirlos ──────────
    REPUESTO_NO_ENCONTRADO(HttpStatus.NOT_FOUND, "Repuesto no encontrado", "repuesto-no-encontrado"),
    PEDIDO_NO_ENCONTRADO(HttpStatus.NOT_FOUND, "Pedido no encontrado", "pedido-no-encontrado"),
    CODIGO_DUPLICADO(HttpStatus.CONFLICT, "Código duplicado", "codigo-duplicado"),
    CONFLICTO_VERSION(HttpStatus.CONFLICT, "El recurso fue modificado por otra persona", "conflicto-version"),
    CONFLICTO_DATOS(HttpStatus.CONFLICT, "Conflicto con los datos existentes", "conflicto-datos"),

    // ── Seguridad ────────────────────────────────────────────────────────────
    // SB-09: CREDENCIALES_INVALIDAS, USUARIO_DUPLICADO y CONTRASENA_INVALIDA desaparecen: el login y
    // las cuentas son de Keycloak. La API solo distingue "no autenticado" de "sin permiso".
    NO_AUTENTICADO(HttpStatus.UNAUTHORIZED, "No autenticado", "no-autenticado"),
    PROHIBIDO(HttpStatus.FORBIDDEN, "Acceso denegado", "prohibido"),
    IDENTIDAD_NO_DISPONIBLE(HttpStatus.SERVICE_UNAVAILABLE, "Servidor de identidad no disponible", "identidad-no-disponible"),

    // ── Errores de la solicitud: formato o contenido inválido ────────────────
    VALIDACION_FALLIDA(HttpStatus.BAD_REQUEST, "Error de validación", "validacion"),
    SOLICITUD_ILEGIBLE(HttpStatus.BAD_REQUEST, "Solicitud ilegible", "solicitud-ilegible"),
    PARAMETRO_INVALIDO(HttpStatus.BAD_REQUEST, "Parámetro inválido", "parametro-invalido"),
    SOLICITUD_INVALIDA(HttpStatus.BAD_REQUEST, "Solicitud inválida", "solicitud-invalida"),

    // ── Errores de protocolo ─────────────────────────────────────────────────
    RECURSO_NO_ENCONTRADO(HttpStatus.NOT_FOUND, "Ruta no encontrada", "recurso-no-encontrado"),
    METODO_NO_PERMITIDO(HttpStatus.METHOD_NOT_ALLOWED, "Método no permitido", "metodo-no-permitido"),
    TIPO_CONTENIDO_NO_SOPORTADO(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Tipo de contenido no soportado", "tipo-contenido-no-soportado"),

    // ── Error técnico: inesperado, el cliente no puede hacer nada ────────────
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
    /** Parte final de la URI "type" del ProblemDetail: https://pevisa.com.pe/errores/\{slug\} */
    public String slug() { return slug; }

    /**
     * Código por defecto para los errores que Spring MVC genera por su cuenta
     * (ruta inexistente, método no permitido, parámetro faltante…), de modo que
     * TODA respuesta de error incluya un `codigo`.
     */
    public static CodigoError porStatus(HttpStatusCode status) {
        return switch (status.value()) {
            case 401 -> NO_AUTENTICADO;
            case 403 -> PROHIBIDO;
            case 404 -> RECURSO_NO_ENCONTRADO;
            case 405 -> METODO_NO_PERMITIDO;
            case 415 -> TIPO_CONTENIDO_NO_SOPORTADO;
            default -> status.is5xxServerError() ? ERROR_INTERNO : SOLICITUD_INVALIDA;
        };
    }
}
