package pe.com.pevisa.repuesto.exception;

/**
 * TODO 2: Base de los errores de negocio.
 *   - Clase abstracta que extiende RuntimeException.
 *   - Campo CodigoError codigo + getter getCodigo().
 *   - Constructor protegido (CodigoError codigo, String mensaje).
 *
 *   Después, hacer que RepuestoNotFoundException y PedidoNotFoundException la extiendan
 *   (conservando sus constructores actuales), y crear CodigoDuplicadoException y
 *   ConflictoVersionException.
 *
 *   Pregunta: ¿qué diferencia hay entre un error de negocio y uno técnico en cuanto a
 *   mensaje al cliente, nivel de log y quién lo corrige?
 */
public abstract class NegocioException {
}
