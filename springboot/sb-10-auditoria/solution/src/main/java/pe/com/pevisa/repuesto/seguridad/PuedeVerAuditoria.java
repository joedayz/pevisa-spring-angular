package pe.com.pevisa.repuesto.seguridad;

import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * El historial de cambios: solo administración.
 *
 * El historial dice QUIÉN cambió cada precio y cada stock, y cuándo. Es información sobre el trabajo de las
 * personas, no solo sobre los repuestos. Por eso es más restringido que el catálogo, aunque ALMACEN pueda
 * hacer esos mismos cambios.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("hasRole('ADMIN')")
public @interface PuedeVerAuditoria {
}
