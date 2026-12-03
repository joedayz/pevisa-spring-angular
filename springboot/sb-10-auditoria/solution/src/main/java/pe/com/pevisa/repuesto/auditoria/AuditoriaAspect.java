package pe.com.pevisa.repuesto.auditoria;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import pe.com.pevisa.repuesto.exception.NegocioException;

/**
 * EL ASPECTO: registra cada operación @Auditada sin tocar el código de la operación.
 *
 * Desde SB-02 usamos aspectos sin escribirlos: @Transactional, @Cacheable y @PreAuthorize funcionan igual.
 * Spring envuelve el bean en un PROXY; la llamada pasa primero por el proxy, que ejecuta el "consejo"
 * (advice) y recién después el método real:
 *
 *     Controller → [ proxy: AuditoriaAspect → transacción → método real de RepuestoService ]
 *
 * Vocabulario:
 *   aspecto     esta clase: una preocupación transversal (auditar) escrita en un solo lugar
 *   punto de corte (pointcut)  QUÉ métodos intercepta: "@annotation(auditada)"
 *   consejo (advice)           QUÉ hace y cuándo: @Around envuelve la llamada (antes y después)
 *   punto de unión (join point) la llamada concreta interceptada (pjp), con sus argumentos
 *
 * Qué registra y qué NO:
 *   sí   acción, usuario, id afectado, resultado (OK / RECHAZADO con su código / ERROR) y duración
 *   no   el cuerpo de la petición ni el resultado completo: pueden traer datos personales, y el registro
 *        de auditoría se conserva y se comparte más que la base de datos. Los valores cambiados están
 *        en el historial de Envers, que tiene su propio control de acceso.
 *
 * Por qué @Order(0): este aspecto debe quedar POR FUERA de la transacción (que tiene LOWEST_PRECEDENCE).
 * Así, cuando registra "OK", la transacción ya hizo commit; si el commit falla, la excepción pasa por aquí
 * y queda "ERROR". Si fuera interno, registraría "OK" de un cambio que después se deshace.
 * AuditoriaIntegracionTest comprueba ese orden en el proxy real.
 *
 * NO usar HIGHEST_PRECEDENCE, aunque parezca lo obvio para "el más externo". Spring necesita que su
 * ExposeInvocationInterceptor (orden HIGHEST_PRECEDENCE + 1) corra antes que cualquier aspecto; con
 * HIGHEST_PRECEDENCE este aspecto quedaba delante de él y cada llamada fallaba con
 * "Required to bind 2 arguments, but only bound 1 (JoinPointMatch was NOT bound in invocation)".
 *
 * Límite (el mismo de @Transactional y @Cacheable): solo intercepta llamadas que pasan por el proxy.
 * Si un método de RepuestoService llama a otro con this.metodo(), esa llamada interna no se audita.
 */
@Aspect
@Component
@Order(0)
public class AuditoriaAspect {

    /** Un logger propio: se puede enviar a otro archivo o sistema, con otra retención, sin tocar el resto. */
    private static final Logger AUDITORIA = LoggerFactory.getLogger("pevisa.auditoria");

    @Around("@annotation(auditada)")
    public Object registrar(ProceedingJoinPoint pjp, Auditada auditada) throws Throwable {
        long inicio = System.nanoTime();
        String usuario = UsuarioActual.nombre();
        Object idEntrada = primerId(pjp.getArgs());
        try {
            Object resultado = pjp.proceed();
            AUDITORIA.info("accion={} usuario={} id={} resultado=OK duracion_ms={}",
                    auditada.accion(), usuario, idEntrada != null ? idEntrada : idDe(resultado), ms(inicio));
            return resultado;
        } catch (NegocioException ex) {
            // Esperado: código duplicado, conflicto de versión, no existe. Se registra el intento rechazado.
            AUDITORIA.warn("accion={} usuario={} id={} resultado=RECHAZADO codigo={} duracion_ms={}",
                    auditada.accion(), usuario, idEntrada, ex.getCodigo(), ms(inicio));
            throw ex;
        } catch (Throwable ex) {
            AUDITORIA.error("accion={} usuario={} id={} resultado=ERROR error={} duracion_ms={}",
                    auditada.accion(), usuario, idEntrada, ex.getClass().getSimpleName(), ms(inicio));
            throw ex;
        }
    }

    /** Por convención, el id afectado es el primer argumento Long (actualizar(id, ...), eliminar(id)). */
    private static Object primerId(Object[] args) {
        for (Object a : args) if (a instanceof Long) return a;
        return null;
    }

    /** En un alta el id no existe hasta guardar: se toma de la propiedad "id" del resultado, si la tiene. */
    private static Object idDe(Object resultado) {
        if (resultado == null) return null;
        BeanWrapperImpl bean = new BeanWrapperImpl(resultado);
        return bean.isReadableProperty("id") ? bean.getPropertyValue("id") : null;
    }

    private static long ms(long inicio) {
        return (System.nanoTime() - inicio) / 1_000_000;
    }
}
