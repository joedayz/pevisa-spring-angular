package pe.com.pevisa.repuesto.auditoria;

/**
 * TODO 7: EL ASPECTO. Anotar con @Aspect, @Component y @Order(0), y escribir un consejo
 *
 *     @Around("@annotation(auditada)")
 *     public Object registrar(ProceedingJoinPoint pjp, Auditada auditada) throws Throwable { ... }
 *
 *   que llame a pjp.proceed() y escriba en el logger "pevisa.auditoria" una línea por operación:
 *     accion, usuario, id afectado, resultado OK | RECHAZADO (NegocioException, con su código) | ERROR, duracion_ms
 *   SIN el cuerpo de la petición. Relanzar siempre la excepción.
 *   Después, poner @Auditada en crear, actualizar y eliminar de RepuestoService.
 *
 *   Preguntas:
 *     - ¿Por qué el aspecto debe quedar por FUERA de la transacción? ¿Qué registraría si quedara por dentro?
 *     - Probar @Order(Ordered.HIGHEST_PRECEDENCE) y hacer un POST. Leer el error. ¿Qué interceptor de Spring
 *       necesita ir antes que cualquier aspecto?
 *     - ¿Qué registra el aspecto que Envers no puede registrar?
 */
public class AuditoriaAspect {
}
