package pe.com.pevisa.repuesto.exception;

/** Un campo o parámetro inválido dentro de un error de validación. */
public record ErrorCampo(String campo, String mensaje) {
}
