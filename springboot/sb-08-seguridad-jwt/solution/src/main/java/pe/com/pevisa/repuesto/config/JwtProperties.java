package pe.com.pevisa.repuesto.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Configuración del JWT (prefijo app.seguridad.jwt).
 *
 * La aplicación NO ARRANCA si el secreto falta o es corto. Es deliberado: un secreto por
 * defecto en application.yml acabaría en producción, y con él cualquiera podría firmar
 * tokens de administrador. El secreto viene de la variable de entorno JWT_SECRET.
 *
 * @param secreto    clave HMAC-SHA256. Mínimo 32 caracteres (256 bits).
 * @param emisor     valor del claim "iss"; el decodificador rechaza tokens de otro emisor.
 * @param expiracion vida del token de acceso.
 */
@Validated
@ConfigurationProperties(prefix = "app.seguridad.jwt")
public record JwtProperties(
        @NotBlank(message = "Falta el secreto del JWT: defina la variable de entorno JWT_SECRET")
        @Size(min = 32, message = "El secreto del JWT debe tener al menos 32 caracteres (256 bits)")
        String secreto,

        @NotBlank(message = "Falta el emisor del JWT")
        String emisor,

        @NotNull(message = "Falta la expiración del JWT")
        Duration expiracion
) {
}
