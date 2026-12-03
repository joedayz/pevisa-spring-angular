package pe.com.pevisa.repuesto.model;

/**
 * Roles de la aplicación.
 *
 *   ADMIN     todo, incluida la gestión de usuarios
 *   ALMACEN   lee y modifica el catálogo (altas, cambios de precio y de stock)
 *   VENTAS    lee el catálogo y el historial de pedidos del ERP
 *   CONSULTA  solo lee el catálogo
 *
 * La misma lista está en el CHECK usuario_roles_rol_ck de V6. Si se agrega un rol
 * hay que tocar ambos: una migración nueva y este enum.
 */
public enum Rol {
    ADMIN, ALMACEN, VENTAS, CONSULTA
}
