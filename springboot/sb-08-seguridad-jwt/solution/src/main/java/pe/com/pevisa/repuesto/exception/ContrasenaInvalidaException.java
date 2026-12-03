package pe.com.pevisa.repuesto.exception;

/**
 * La contraseña no cumple la política. Responde 400.
 *
 * Existe además de las anotaciones de Bean Validation porque hay una regla que ninguna
 * anotación de longitud cubre bien: BCrypt rechaza contraseñas de más de 72 BYTES, y un
 * carácter como la "ñ" ocupa 2. Sin este control, una contraseña larga con acentos
 * terminaría en un 500 al intentar cifrarla.
 */
public class ContrasenaInvalidaException extends NegocioException {

    public ContrasenaInvalidaException(String motivo) {
        super(CodigoError.CONTRASENA_INVALIDA, motivo);
    }
}
