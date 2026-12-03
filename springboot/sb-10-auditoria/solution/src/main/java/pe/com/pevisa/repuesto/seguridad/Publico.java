package pe.com.pevisa.repuesto.seguridad;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marca un endpoint que NO exige token. Solo sirve para el contrato OpenAPI: indica que
 * el endpoint no lleva candado ni respuesta 401.
 *
 * No concede acceso por sí sola. Quién entra sin token lo decide SeguridadConfig; esta
 * anotación debe coincidir con esa lista (OpenApiContratoTest comprueba que el login
 * es el único endpoint documentado como público).
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Publico {
}
