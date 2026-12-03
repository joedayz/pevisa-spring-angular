package pe.com.pevisa.repuesto.seguridad;

import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Cualquier rol puede leer el catálogo de repuestos.
 *
 * Es una anotación compuesta sobre @PreAuthorize: la matriz de permisos queda en cuatro
 * archivos con nombres de negocio, en lugar de expresiones SpEL repartidas por los controllers.
 * Cambiar quién puede hacer qué es editar una línea aquí.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("hasAnyRole('CONSULTA','VENTAS','ALMACEN','ADMIN')")
public @interface PuedeLeerCatalogo {
}
