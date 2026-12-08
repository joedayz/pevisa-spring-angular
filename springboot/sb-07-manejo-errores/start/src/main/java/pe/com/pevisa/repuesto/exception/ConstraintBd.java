package pe.com.pevisa.repuesto.exception;

import java.util.Locale;
import java.util.Optional;

/**
 *   Pregunta: ¿por qué funciona esto gracias a SB-04? ¿qué pasaría con constraints sin nombre?
 *   Pista para los tests: H2 antepone esquema y sufijos al nombre; usa "contains", no "equals".
 */
public final class ConstraintBd {

    public static final String CODIGO_UNICO = "repuestos_codigo_uq";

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

    public static CodigoError codigoPara(Throwable error) {
        String nombre = nombre(error).orElse(mensajeRaiz(error));
        return nombre.contains(CODIGO_UNICO) ? CodigoError.CODIGO_DUPLICADO : CodigoError.CONFLICTO_DATOS;
    }

    private static String mensajeRaiz(Throwable error) {
        Throwable raiz = error;
        while (raiz.getCause() != null && raiz.getCause() != raiz) raiz = raiz.getCause();
        return raiz.getMessage() == null ? "" : raiz.getMessage().toLowerCase(Locale.ROOT);
    }
}
