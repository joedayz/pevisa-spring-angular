package pe.com.pevisa.repuesto.model;

/**
 * Roles de la aplicación.
 *
 *   ADMIN     todo, incluida la gestión de usuarios
 *   ALMACEN   lee y modifica el catálogo (altas, cambios de precio y de stock)
 *   VENTAS    lee el catálogo y el historial de pedidos del ERP
 *   CONSULTA  solo lee el catálogo
 *
 * TODO 1: crear db/migration/V6__crear_usuarios_y_roles.sql para Postgres (BIGSERIAL, COMMENT ON...).
 *         La versión H2 ya está en db/migration-test y sirve de guía. Pregunta: ¿por qué la migración
 *         NO inserta un usuario administrador?
 *
 * La misma lista está en el CHECK usuario_roles_rol_ck de V6. Si se agrega un rol
 * hay que tocar ambos: una migración nueva y este enum.
 */
public enum Rol {
    ADMIN, ALMACEN, VENTAS, CONSULTA
}
