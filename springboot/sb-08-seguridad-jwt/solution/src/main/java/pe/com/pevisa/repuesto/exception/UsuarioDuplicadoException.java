package pe.com.pevisa.repuesto.exception;

/** Ya existe un usuario con ese nombre. Responde 409. */
public class UsuarioDuplicadoException extends NegocioException {

    public UsuarioDuplicadoException(String username) {
        super(CodigoError.USUARIO_DUPLICADO, "Ya existe un usuario con el nombre: " + username);
    }
}
