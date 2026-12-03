package pe.com.pevisa.repuesto.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;
import java.util.stream.Collectors;

/**
 * Sin cambios respecto a SB-01.
 * En SB-07 crece con manejo de DataIntegrityViolationException
 * (cuando Postgres rechaza un código duplicado por constraint UNIQUE).
 */
/**
 * TODO 10: Reescribir este handler (conservando los dos @ExceptionHandler que existen hoy).
 *   a) Extender ResponseEntityExceptionHandler: así Spring MVC ya traduce a ProblemDetail
 *      los errores de protocolo (405, 415, parámetro ausente...).
 *   b) Un método problema(CodigoError, String) que arme el ProblemDetail con título, type
 *      "https://pevisa.com.pe/errores/{slug}" y la propiedad "codigo".
 *   c) @ExceptionHandler(NegocioException.class): log WARN sin stack trace.
 *   d) Sobrescribir handleMethodArgumentNotValid y handleHandlerMethodValidationException:
 *      400 VALIDACION_FALLIDA con la lista "errores" (todos los campos, no solo el primero).
 *   e) Sobrescribir handleHttpMessageNotReadable y handleTypeMismatch: mensajes propios,
 *      SIN el texto del parser ni el valor recibido.
 *   f) @ExceptionHandler(DataIntegrityViolationException.class): usar ConstraintBd; el mensaje
 *      del driver (SQL, tablas) NUNCA llega al cliente.
 *   g) @ExceptionHandler(OptimisticLockingFailureException.class): 409 CONFLICTO_VERSION.
 *   h) @ExceptionHandler(Exception.class): 500 genérico, log ERROR con stack trace y un errorId
 *      (UUID) que va tanto en el log como en la respuesta.
 *   i) Sobrescribir handleExceptionInternal: llamar a super PRIMERO y luego agregar "codigo" al
 *      ProblemDetail del resultado si no lo tiene. Pregunta: ¿por qué después y no antes?
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(PedidoNotFoundException.class)
    public ProblemDetail handlePedidoNotFound(PedidoNotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Pedido no encontrado");
        problem.setType(URI.create("https://pevisa.com.pe/errores/pedido-no-encontrado"));
        return problem;
    }

    @ExceptionHandler(RepuestoNotFoundException.class)
    public ProblemDetail handleNotFound(RepuestoNotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Repuesto no encontrado");
        problem.setType(URI.create("https://pevisa.com.pe/errores/repuesto-no-encontrado"));
        return problem;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        String detalle = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .collect(Collectors.joining(", "));
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detalle);
        problem.setTitle("Error de validación");
        problem.setType(URI.create("https://pevisa.com.pe/errores/validacion"));
        return problem;
    }
}
