package pe.com.pevisa.repuesto.auditoria;

/**
 * TODO 3: Un método estático nombre() que devuelva el nombre del usuario del SecurityContext
 *         (desde SB-09 es preferred_username), o "sistema" si no hay autenticación o es anónima.
 *         Pregunta: ¿por qué "sistema" y no null? ¿Y por qué no "anonymousUser"?
 *         Lo usarán las tres piezas de auditoría: Spring Data, Envers y el aspecto.
 */
public final class UsuarioActual {

    public static final String SISTEMA = "sistema";

    private UsuarioActual() {
    }

    public static String nombre() {
        return SISTEMA; // TODO 3
    }
}
