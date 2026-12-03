package pe.com.pevisa.repuesto.auditoria;

/**
 * TODO 4: @Configuration + @EnableJpaAuditing(auditorAwareRef = "auditor") y un bean
 *         AuditorAware<String> auditor() que devuelva Optional.of(UsuarioActual.nombre()).
 *         Después, en Repuesto: @EntityListeners(AuditingEntityListener.class), campos createdBy y updatedBy
 *         con @CreatedBy y @LastModifiedBy, y reemplazar @PrePersist/@PreUpdate por @CreatedDate/@LastModifiedDate.
 *         Agregar createdBy y updatedBy a RepuestoResponse (y en RepuestoMapper, ignorarlos en toEntity y actualizarEntidad).
 *         Pregunta: al quitar @PrePersist, ¿qué tests con @DataJpaTest empiezan a fallar y por qué?
 */
public class AuditoriaConfig {
}
