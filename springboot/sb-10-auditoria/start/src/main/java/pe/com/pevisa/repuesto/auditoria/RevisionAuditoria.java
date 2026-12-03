package pe.com.pevisa.repuesto.auditoria;

/**
 * TODO 5: Entidad de revisión de Envers (@Entity, @Table(name = "revision_auditoria"),
 *         @RevisionEntity(UsuarioRevisionListener.class)) con:
 *           Long id   (@Id @GeneratedValue IDENTITY @RevisionNumber)
 *           Instant momento (@RevisionTimestamp)
 *           String usuario
 *         Crear UsuarioRevisionListener (implements org.hibernate.envers.RevisionListener) que llene el usuario.
 *         En Repuesto: @Audited en la clase y @NotAudited en version y en los cuatro campos de autoría.
 *         En DataSourceConfig: agregar "pe.com.pevisa.repuesto.auditoria" a setPackagesToScan y la propiedad
 *         org.hibernate.envers.store_data_at_delete = true.
 *         Pregunta: ¿qué error da la aplicación al arrancar si se olvida el paquete en setPackagesToScan?
 */
public class RevisionAuditoria {
}
