package pe.com.pevisa.repuesto.auditoria;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marca una operación de negocio que debe quedar en el registro de auditoría.
 *
 * Es solo una marca: no tiene código. Quien hace el trabajo es AuditoriaAspect, que intercepta cada
 * método con esta anotación. El método no cambia ni una línea.
 *
 * Por qué una anotación y no una regla por nombre ("todos los métodos que empiezan con crear"):
 * con la anotación, lo auditado es explícito y se ve en el propio método. Una regla por nombre
 * audita de más o de menos en silencio cuando alguien renombra un método.
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Auditada {

    /** Nombre de la acción en el registro, p. ej. "REPUESTO_ACTUALIZADO". Estable: lo buscan los reportes. */
    String accion();
}
