package pe.com.pevisa.repuesto.exception;

/**
 * Un campo o parámetro inválido dentro de un error de validación.
 * La respuesta lista TODOS los que fallaron, no solo el primero, para que el
 * formulario de Angular marque cada campo sin ir adivinando de a uno.
 */
public record ErrorCampo(String campo, String mensaje) {
}
