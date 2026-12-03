package pe.com.pevisa.repuesto.auditoria;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Lista: marca una operación que debe quedar en el registro de auditoría. No tiene código: el trabajo lo
 * hace AuditoriaAspect. Usarla en crear, actualizar y eliminar de RepuestoService (TODO 7).
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Auditada {
    String accion();
}
