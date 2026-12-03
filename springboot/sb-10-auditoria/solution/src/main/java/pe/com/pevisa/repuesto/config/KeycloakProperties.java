package pe.com.pevisa.repuesto.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Dónde está Keycloak y qué tokens acepta esta API (prefijo app.seguridad.keycloak).
 *
 * A diferencia de SB-08, aquí NO hay ningún secreto: la API solo necesita la clave PÚBLICA de
 * Keycloak para verificar firmas, y la descarga de jwkSetUri. Robar esta configuración no permite
 * emitir tokens.
 *
 * @param issuerUri  valor exacto del claim "iss". Debe coincidir carácter por carácter con lo que
 *                   Keycloak escribe en el token (incluido host y puerto).
 * @param jwkSetUri  URL de las claves públicas del realm. Se consulta en la primera petición, no al
 *                   arrancar: la API levanta aunque Keycloak esté caído.
 * @param audiencia  valor que debe aparecer en el claim "aud". Es lo que impide que un token emitido
 *                   para OTRA aplicación del mismo realm sirva aquí.
 */
@Validated
@ConfigurationProperties(prefix = "app.seguridad.keycloak")
public record KeycloakProperties(
        @NotBlank(message = "Falta app.seguridad.keycloak.issuer-uri (KEYCLOAK_ISSUER_URI)") String issuerUri,
        @NotBlank(message = "Falta app.seguridad.keycloak.jwk-set-uri (KEYCLOAK_JWK_SET_URI)") String jwkSetUri,
        @NotBlank(message = "Falta app.seguridad.keycloak.audiencia") String audiencia
) {
}
