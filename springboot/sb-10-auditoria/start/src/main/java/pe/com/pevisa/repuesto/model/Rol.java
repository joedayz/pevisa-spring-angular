package pe.com.pevisa.repuesto.model;

/**
 * Roles de la aplicación.
 *
 *   ADMIN     todo, incluida la gestión de usuarios
 *   ALMACEN   lee y modifica el catálogo (altas, cambios de precio y de stock)
 *   VENTAS    lee el catálogo y el historial de pedidos del ERP
 *   CONSULTA  solo lee el catálogo
 *
 * SB-09: los roles se administran en Keycloak (roles de realm, ver keycloak/pevisa-realm.json).
 * Este enum sigue siendo la lista de roles que la API ENTIENDE: KeycloakRolesConverter descarta
 * cualquier otro. Si se crea un rol nuevo en Keycloak, también hay que agregarlo aquí y en las
 * anotaciones de permisos; si no, nadie lo verá.
 */
public enum Rol {
    ADMIN, ALMACEN, VENTAS, CONSULTA
}
