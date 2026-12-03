package pe.com.pevisa.repuesto.exception;

/**
 * Base de los errores de NEGOCIO: situaciones esperadas que el cliente puede
 * entender y corregir (no existe, está duplicado, alguien lo modificó antes).
 *
 * Diferencia con un error TÉCNICO (NullPointerException, base de datos caída):
 *
 *                      Negocio                    Técnico
 *   Mensaje al cliente  el real (es seguro)        genérico + errorId
 *   Nivel de log        WARN, sin stack trace      ERROR, con stack trace
 *   Status              4xx                        5xx
 *   Quién lo arregla    quien llamó a la API       el equipo de desarrollo
 *
 * Es una RuntimeException para no obligar a declarar `throws` en cada capa;
 * el GlobalExceptionHandler la convierte en una respuesta HTTP.
 * El mensaje de estas excepciones se muestra tal cual al cliente: nunca debe
 * incluir datos internos (SQL, rutas, nombres de clases).
 */
public abstract class NegocioException extends RuntimeException {

    private final CodigoError codigo;

    protected NegocioException(CodigoError codigo, String mensaje) {
        super(mensaje);
        this.codigo = codigo;
    }

    public CodigoError getCodigo() {
        return codigo;
    }
}
