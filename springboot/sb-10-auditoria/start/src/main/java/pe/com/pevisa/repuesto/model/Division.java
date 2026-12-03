package pe.com.pevisa.repuesto.model;

/**
 * Divisiones comerciales permitidas.
 *
 * La misma lista existe en TRES sitios: este enum (validación en Java, mensaje
 * claro al cliente), el CHECK repuestos_division_ck de V4 y la tabla divisiones
 * de V3. Si se agrega una división hay que tocar los tres. A cambio de esa
 * duplicación, el cliente recibe un 400 explicando qué valores son válidos y
 * no un error de la base de datos. La alternativa sin duplicar es una clave
 * foránea hacia la tabla divisiones (un cambio de esquema para otra sesión).
 */
public enum Division {
    EMPAQUETADURAS, BOSCH, BATERIAS, DENSO, CONTINENTAL;

    public static boolean esValida(String valor) {
        for (Division d : values()) {
            if (d.name().equals(valor)) return true;
        }
        return false;
    }
}
