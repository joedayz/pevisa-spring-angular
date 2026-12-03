package pe.com.pevisa.repuesto.service;

/**
 * TODO 6: @Service con historial(Long id) que use AuditReaderFactory.get(em).createQuery()
 *           .forRevisionsOfEntity(Repuesto.class, false, true)
 *           .add(AuditEntity.id().eq(id)).addOrder(AuditEntity.revisionNumber().asc())
 *         Cada fila es [Repuesto, RevisionAuditoria, RevisionType]. Comparar cada versión con la anterior
 *         y devolver solo los campos que cambiaron (CambioRepuestoResponse).
 *         Sin revisiones y el repuesto no existe: RepuestoNotFoundException.
 *         Pregunta: precio 100.0 y 100.00, ¿son el mismo precio? ¿Qué dice equals() de BigDecimal?
 *         Exponerlo en GET /api/v1/repuestos/{id}/historial con una anotación nueva @PuedeVerAuditoria (solo ADMIN).
 *         Pregunta: ALMACEN hace los cambios. ¿Por qué no puede ver el historial?
 */
public class HistorialService {
}
