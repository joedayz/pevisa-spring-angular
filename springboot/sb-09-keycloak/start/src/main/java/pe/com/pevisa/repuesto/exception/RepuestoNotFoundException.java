package pe.com.pevisa.repuesto.exception;

/** El repuesto solicitado no existe. Responde 404 con código REPUESTO_NO_ENCONTRADO. */
public class RepuestoNotFoundException extends NegocioException {

    public RepuestoNotFoundException(Long id) {
        super(CodigoError.REPUESTO_NO_ENCONTRADO, "No se encontró el repuesto con id: " + id);
    }

    public RepuestoNotFoundException(String codigo) {
        super(CodigoError.REPUESTO_NO_ENCONTRADO, "No se encontró el repuesto con código: " + codigo);
    }
}
