package pe.com.pevisa.repuesto.exception;

import java.util.Optional;

/**
 * TODO 5: Identificar QUÉ constraint de la BD se violó.
 *   nombre(Throwable): recorrer la cadena de causas buscando
 *     org.hibernate.exception.ConstraintViolationException y devolver getConstraintName() en minúsculas.
 *   codigoPara(Throwable): CODIGO_DUPLICADO si el nombre contiene "repuestos_codigo_uq";
 *     si no, CONFLICTO_DATOS (agregar ese valor al enum en el TODO 1).
 *
 *   Pregunta: ¿por qué funciona esto gracias a SB-04? ¿qué pasaría con constraints sin nombre?
 *   Pista para los tests: H2 antepone esquema y sufijos al nombre; usa "contains", no "equals".
 */
public final class ConstraintBd {

    private ConstraintBd() {
    }

    public static Optional<String> nombre(Throwable error) {
        return Optional.empty();
    }
}
