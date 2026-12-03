package pe.com.pevisa.repuesto.auditoria;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

import java.util.Optional;

/**
 * Activa @CreatedBy, @LastModifiedBy, @CreatedDate y @LastModifiedDate en las entidades.
 *
 * Reemplaza los @PrePersist / @PreUpdate de SB-02: aquellos solo sabían CUÁNDO; esto sabe también QUIÉN.
 */
@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditor")
public class AuditoriaConfig {

    @Bean
    public AuditorAware<String> auditor() {
        return () -> Optional.of(UsuarioActual.nombre());
    }
}
