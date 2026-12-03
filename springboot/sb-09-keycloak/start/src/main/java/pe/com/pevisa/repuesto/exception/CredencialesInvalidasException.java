package pe.com.pevisa.repuesto.exception;

/**
 * Usuario o contraseña incorrectos. Responde 401.
 *
 * El mensaje es SIEMPRE el mismo, sin importar la causa real (el usuario no existe, la
 * contraseña no coincide, la cuenta está desactivada). Si cada causa tuviera su propio
 * mensaje, cualquiera podría averiguar qué usuarios existen probando nombres.
 * La causa real se escribe en el log del servidor, no en la respuesta.
 */
public class CredencialesInvalidasException extends NegocioException {

    public CredencialesInvalidasException() {
        super(CodigoError.CREDENCIALES_INVALIDAS, "Usuario o contraseña incorrectos.");
    }
}
