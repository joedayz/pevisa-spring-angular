package pe.com.pevisa.repuesto.seguridad;

import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Crear, reemplazar y eliminar repuestos: almacén y administración.
 *
 * Es una anotación compuesta sobre @PreAuthorize: la matriz de permisos queda en cuatro
 * archivos con nombres de negocio, en lugar de expresiones SpEL repartidas por los controllers.
 * Cambiar quién puede hacer qué es editar una línea aquí.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("hasAnyRole('ALMACEN','ADMIN')")
public @interface PuedeModificarCatalogo {
}
