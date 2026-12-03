package pe.com.pevisa.repuesto.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Orígenes que pueden llamar a la API desde un navegador (app.seguridad.cors).
 * Lista explícita: nunca "*".
 */
@ConfigurationProperties(prefix = "app.seguridad.cors")
public record CorsProperties(List<String> origenesPermitidos) {

    public CorsProperties {
        origenesPermitidos = origenesPermitidos == null ? List.of() : List.copyOf(origenesPermitidos);
    }
}
