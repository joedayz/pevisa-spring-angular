package pe.com.pevisa.repuesto.model;


public enum Division {
    EMPAQUETADURAS, BOSCH, BATERIAS, DENSO, CONTINENTAL;

    public static boolean esValida(String valor) {
        for (Division d : values()) {
            if (d.name().equals(valor)) return true;
        }
        return false;
    }
}
