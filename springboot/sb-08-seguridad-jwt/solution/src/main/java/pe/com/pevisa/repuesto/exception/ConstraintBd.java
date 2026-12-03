package pe.com.pevisa.repuesto.exception;

import java.util.Locale;
import java.util.Optional;

/**
 * Identifica QUÉ constraint de la base de datos se violó, para traducirla a un
 * error de negocio en lugar de devolver un 500 con el mensaje del driver.
 *
 * Funciona porque desde SB-04 las constraints tienen nombre explícito
 * (repuestos_codigo_uq, repuestos_division_ck…). Con nombres autogenerados por
 * Postgres habría que adivinar por el texto del error.
 *
 * Hibernate expone el nombre en org.hibernate.exception.ConstraintViolationException.
 * Si no lo trae, se busca en el mensaje de la causa raíz como respaldo.
 */
public final class ConstraintBd {

    public static final String CODIGO_UNICO = "repuestos_codigo_uq";
    public static final String USERNAME_UNICO = "usuarios_username_uq";

    private ConstraintBd() {
    }

    /** Nombre de la constraint violada en minúsculas, si se puede determinar. */
    public static Optional<String> nombre(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof org.hibernate.exception.ConstraintViolationException cve
                    && cve.getConstraintName() != null) {
                return Optional.of(cve.getConstraintName().toLowerCase(Locale.ROOT));
            }
            if (t.getCause() == t) break;
        }
        return Optional.empty();
    }

    /**
     * Código de negocio que corresponde a la violación. Se usa "contains" porque
     * H2 (tests) antepone esquema y sufijos al nombre; Postgres devuelve el nombre exacto.
     */
    public static CodigoError codigoPara(Throwable error) {
        String nombre = nombre(error).orElse(mensajeRaiz(error));
        if (nombre.contains(CODIGO_UNICO)) return CodigoError.CODIGO_DUPLICADO;
        if (nombre.contains(USERNAME_UNICO)) return CodigoError.USUARIO_DUPLICADO;
        return CodigoError.CONFLICTO_DATOS;
    }

    private static String mensajeRaiz(Throwable error) {
        Throwable raiz = error;
        while (raiz.getCause() != null && raiz.getCause() != raiz) raiz = raiz.getCause();
        return raiz.getMessage() == null ? "" : raiz.getMessage().toLowerCase(Locale.ROOT);
    }
}
