package pe.com.pevisa.repuesto.seguridad;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Convierte los fallos de seguridad del FILTRO en respuestas problem+json.
 *
 * El problema: los errores de seguridad ocurren en la cadena de filtros, ANTES de que
 * Spring MVC despache la petición, y por eso @RestControllerAdvice no los ve. Sin esta
 * clase, un 401 o un 403 saldría con el formato de error por defecto (HTML o JSON de
 * Spring Boot) y no con el nuestro.
 *
 * La solución: delegar en el HandlerExceptionResolver de MVC. Así el 401 y el 403 pasan por
 * GlobalExceptionHandler, y hay un solo lugar donde se decide el formato de un error.
 */
public class ManejadorErroresSeguridad implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final HandlerExceptionResolver resolver;

    public ManejadorErroresSeguridad(HandlerExceptionResolver resolver) {
        this.resolver = resolver;
    }

    /** 401: no hay credenciales, o el token no es válido. */
    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException ex) {
        resolver.resolveException(request, response, null, ex);
    }

    /** 403: autenticado, pero sin permiso (reglas de URL a nivel de filtro). */
    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException ex) {
        resolver.resolveException(request, response, null, ex);
    }
}
