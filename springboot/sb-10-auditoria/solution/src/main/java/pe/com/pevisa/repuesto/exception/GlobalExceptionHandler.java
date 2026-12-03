package pe.com.pevisa.repuesto.exception;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Único lugar donde una excepción se convierte en respuesta HTTP.
 *
 * Los controllers y services no construyen respuestas de error: lanzan una
 * excepción con significado y este handler decide status, cuerpo y log.
 *
 * Extiende ResponseEntityExceptionHandler, que ya traduce a ProblemDetail las
 * excepciones propias de Spring MVC (ruta inexistente, método no permitido,
 * parámetro faltante, tipo de contenido no soportado…). Aquí se sobrescriben
 * las que necesitan nuestro formato y se agrega el resto:
 *
 *   NegocioException                  → status del código de error, log WARN
 *   Validación (cuerpo y parámetros)  → 400 con la lista de campos inválidos
 *   Constraint de la base de datos    → 409, sin exponer el mensaje del driver
 *   Bloqueo optimista                 → 409 CONFLICTO_VERSION
 *   Cualquier otra excepción          → 500 genérico con errorId, log ERROR
 *
 * Todas las respuestas son application/problem+json (RFC 7807) e incluyen la
 * propiedad `codigo` (ver CodigoError).
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final String BASE_TYPE = "https://pevisa.com.pe/errores/";

    // ══════════════════════════════════════════════════════════════════════
    // Errores de negocio
    // ══════════════════════════════════════════════════════════════════════

    @ExceptionHandler(NegocioException.class)
    public ProblemDetail manejarNegocio(NegocioException ex, HttpServletRequest request) {
        // WARN y sin stack trace: es una situación esperada, no un fallo del sistema.
        log.warn("{} {} -> {} ({})", request.getMethod(), request.getRequestURI(),
                ex.getCodigo().status().value(), ex.getCodigo());
        return problema(ex.getCodigo(), ex.getMessage());
    }

    // ══════════════════════════════════════════════════════════════════════
    // Seguridad (SB-08)
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Sin credenciales, o con un token ausente, mal formado, de otro emisor o vencido.
     * La respuesta es siempre la misma: decirle a quien ataca POR QUÉ falló la validación
     * del token (firma, emisor, caducidad) solo le da pistas.
     *
     * Llega aquí por dos caminos: el filtro de seguridad (vía ManejadorErroresSeguridad)
     * y las excepciones lanzadas dentro de un controller. Un solo formato para ambos.
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ProblemDetail> manejarNoAutenticado(AuthenticationException ex, HttpServletRequest request) {
        log.warn("{} {} -> 401 ({})", request.getMethod(), request.getRequestURI(), ex.getClass().getSimpleName());
        ProblemDetail pd = problema(CodigoError.NO_AUTENTICADO,
                "Credenciales ausentes, inválidas o vencidas. Inicie sesión nuevamente.");
        return ResponseEntity.status(pd.getStatus())
                .header(org.springframework.http.HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(pd);
    }

    /**
     * No se pudo VERIFICAR el token por un problema del servidor (típicamente, Keycloak no responde al pedir
     * sus claves públicas). No es culpa del cliente: un 401 lo mandaría a iniciar sesión otra vez, sin
     * resultado. Es más específica que AuthenticationException, así que Spring elige este método.
     * Log ERROR con la causa; el cliente no ve la URL interna de Keycloak.
     */
    @ExceptionHandler(AuthenticationServiceException.class)
    public ProblemDetail manejarIdentidadNoDisponible(AuthenticationServiceException ex, HttpServletRequest request) {
        log.error("{} {} -> 503: no se pudo verificar el token ({})", request.getMethod(), request.getRequestURI(), ex.getMessage());
        return problema(CodigoError.IDENTIDAD_NO_DISPONIBLE,
                "No se pudo verificar la sesión porque el servidor de identidad no responde. Intente en unos minutos.");
    }

    /** Autenticado, pero su rol no alcanza para esta operación. */
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail manejarProhibido(AccessDeniedException ex, HttpServletRequest request) {
        log.warn("{} {} -> 403 acceso denegado", request.getMethod(), request.getRequestURI());
        return problema(CodigoError.PROHIBIDO, "No tiene permiso para realizar esta operación.");
    }

    // ══════════════════════════════════════════════════════════════════════
    // Base de datos y concurrencia
    // ══════════════════════════════════════════════════════════════════════

    /**
     * La base de datos rechazó la operación. El pre-chequeo del Service (existsByCodigo)
     * da un mensaje amable, pero solo la constraint es una garantía: dos peticiones
     * simultáneas pueden pasar el pre-chequeo y la segunda choca con el UNIQUE.
     * El mensaje del driver (nombres de tablas, SQL, valores) NUNCA llega al cliente.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail manejarIntegridad(DataIntegrityViolationException ex, HttpServletRequest request) {
        CodigoError codigo = ConstraintBd.codigoPara(ex);
        log.warn("{} {} -> violación de constraint '{}' ({})", request.getMethod(), request.getRequestURI(),
                ConstraintBd.nombre(ex).orElse("desconocida"), codigo);
        String detalle = switch (codigo) {
            case CODIGO_DUPLICADO -> "Ya existe un repuesto con ese código.";
            default -> "La operación entra en conflicto con los datos existentes.";
        };
        return problema(codigo, detalle);
    }

    /** Hibernate detectó que la fila cambió desde que se leyó (columna @Version). */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ProblemDetail manejarBloqueoOptimista(OptimisticLockingFailureException ex, HttpServletRequest request) {
        log.warn("{} {} -> conflicto de versión", request.getMethod(), request.getRequestURI());
        return problema(CodigoError.CONFLICTO_VERSION,
                "El recurso fue modificado por otra persona. Vuelva a cargarlo y repita el cambio.");
    }

    // ══════════════════════════════════════════════════════════════════════
    // Validación y solicitudes mal formadas (sobrescriben a Spring MVC)
    // ══════════════════════════════════════════════════════════════════════

    /** @Valid sobre el cuerpo: lista TODOS los campos inválidos. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<ErrorCampo> errores = new ArrayList<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(e -> errores.add(new ErrorCampo(e.getField(), e.getDefaultMessage())));
        ex.getBindingResult().getGlobalErrors()
                .forEach(e -> errores.add(new ErrorCampo(e.getObjectName(), e.getDefaultMessage())));
        return validacion(ex, errores, headers, request);
    }

    /** Restricciones sobre @RequestParam y @PathVariable (@Min, @Max, @Pattern…). */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<ErrorCampo> errores = new ArrayList<>();
        ex.getParameterValidationResults().forEach(resultado -> {
            String parametro = resultado.getMethodParameter().getParameterName();
            resultado.getResolvableErrors()
                    .forEach(e -> errores.add(new ErrorCampo(parametro, e.getDefaultMessage())));
        });
        return validacion(ex, errores, headers, request);
    }

    /** JSON mal formado o con un tipo incorrecto. No se devuelve el mensaje del parser: expone clases internas. */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        log.warn("Cuerpo ilegible: {}", ex.getMostSpecificCause().getMessage());
        ProblemDetail pd = problema(CodigoError.SOLICITUD_ILEGIBLE,
                "El cuerpo de la solicitud no es un JSON válido o contiene un valor del tipo incorrecto.");
        return handleExceptionInternal(ex, pd, headers, status, request);
    }

    /** Por ejemplo GET /repuestos/abc cuando el id es numérico. No se repite el valor recibido. */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String nombre = ex.getPropertyName() == null ? "desconocido" : ex.getPropertyName();
        ProblemDetail pd = problema(CodigoError.PARAMETRO_INVALIDO,
                "El parámetro '" + nombre + "' tiene un formato inválido.");
        pd.setProperty("errores", List.of(new ErrorCampo(nombre, "formato inválido")));
        return handleExceptionInternal(ex, pd, headers, status, request);
    }

    /**
     * Todo error que Spring MVC genera por su cuenta (ruta inexistente, método no
     * permitido, parámetro ausente…) pasa por aquí. Si todavía no tiene `codigo`, se
     * le asigna uno según el status, y se reemplaza el título en inglés por el del
     * catálogo, de modo que ninguna respuesta de error salga sin él.
     *
     * Se enriquece DESPUÉS de llamar a super: en esos casos `body` llega null y es
     * super quien construye el ProblemDetail a partir de la excepción.
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body,
            HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        ResponseEntity<Object> respuesta = super.handleExceptionInternal(ex, body, headers, statusCode, request);
        if (respuesta != null && respuesta.getBody() instanceof ProblemDetail pd
                && (pd.getProperties() == null || !pd.getProperties().containsKey("codigo"))) {
            CodigoError codigo = CodigoError.porStatus(statusCode);
            pd.setProperty("codigo", codigo.name());
            pd.setTitle(codigo.titulo());
            pd.setType(URI.create(BASE_TYPE + codigo.slug()));
        }
        return respuesta;
    }

    // ══════════════════════════════════════════════════════════════════════
    // Error técnico: lo que nadie previó
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Red de seguridad. El cliente recibe un mensaje genérico y un errorId; el
     * detalle y el stack trace quedan solo en el log, junto al mismo errorId.
     * Así soporte puede pedir "el errorId" y encontrar la causa exacta sin
     * que el cliente haya visto jamás un SQL, una ruta o el nombre de una clase.
     */
    @ExceptionHandler(Exception.class)
    public ProblemDetail manejarInesperado(Exception ex, HttpServletRequest request) {
        String errorId = UUID.randomUUID().toString();
        log.error("Error no controlado errorId={} {} {}", errorId, request.getMethod(), request.getRequestURI(), ex);
        ProblemDetail pd = problema(CodigoError.ERROR_INTERNO,
                "Ocurrió un error inesperado. Si continúa, informe el errorId al equipo de soporte.");
        pd.setProperty("errorId", errorId);
        return pd;
    }

    // ══════════════════════════════════════════════════════════════════════
    // Utilitarios
    // ══════════════════════════════════════════════════════════════════════

    private ResponseEntity<Object> validacion(Exception ex, List<ErrorCampo> errores,
            HttpHeaders headers, WebRequest request) {
        log.warn("Validación fallida: {}", errores);
        ProblemDetail pd = problema(CodigoError.VALIDACION_FALLIDA,
                "La solicitud tiene " + errores.size() + " valor(es) inválido(s). Revise la lista 'errores'.");
        pd.setProperty("errores", errores);
        return handleExceptionInternal(ex, pd, headers, CodigoError.VALIDACION_FALLIDA.status(), request);
    }

    private ProblemDetail problema(CodigoError codigo, String detalle) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(codigo.status(), detalle);
        pd.setTitle(codigo.titulo());
        pd.setType(URI.create(BASE_TYPE + codigo.slug()));
        pd.setProperty("codigo", codigo.name());
        return pd;
    }
}
