package pe.com.pevisa.repuesto.exception;

/**
 * Ya existe un repuesto con ese código. Responde 409.
 *
 * Reemplaza al IllegalArgumentException de SB-01 a SB-06, que terminaba en 500:
 * una excepción genérica de Java no dice qué hacer con ella. Una excepción de
 * negocio con su propio tipo sí.
 */
public class CodigoDuplicadoException extends NegocioException {

    public CodigoDuplicadoException(String codigo) {
        super(CodigoError.CODIGO_DUPLICADO, "Ya existe un repuesto con el código: " + codigo);
    }
}
