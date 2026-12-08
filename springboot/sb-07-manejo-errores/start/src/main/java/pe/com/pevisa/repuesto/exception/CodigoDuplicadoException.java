package pe.com.pevisa.repuesto.exception;


public class CodigoDuplicadoException extends NegocioException{

    public CodigoDuplicadoException(String codigo) {
        super(CodigoError.CODIGO_DUPLICADO, "Ya existe un repuesto con el código: " + codigo);
    }
}
