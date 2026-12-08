package pe.com.pevisa.repuesto.exception;

/**
 *   Después, hacer que RepuestoNotFoundException y PedidoNotFoundException la extiendan
 *   (conservando sus constructores actuales), y crear CodigoDuplicadoException y
 *   ConflictoVersionException.
 *
 *   Pregunta: ¿qué diferencia hay entre un error de negocio y uno técnico en cuanto a
 *   mensaje al cliente, nivel de log y quién lo corrige?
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
