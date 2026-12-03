package pe.com.pevisa.repuesto.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtAudienceValidator;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

/**
 * Validación de los tokens que emite Keycloak.
 *
 * CAMBIO RESPECTO A SB-08: era la única clase que tenía que cambiar, y así fue.
 *   SB-08  HS256 con un secreto compartido; la API firmaba y verificaba.
 *   SB-09  RS256: Keycloak firma con su clave PRIVADA y la API verifica con la PÚBLICA, que descarga
 *          del endpoint JWKS del realm. Desaparecen el JwtEncoder, el secreto y JWT_SECRET.
 *
 * Qué se comprueba en cada token, y qué ataque evita cada regla (observado en tokens reales de
 * Keycloak 26.8.2, ver la guía):
 *   firma RS256      un token firmado por otro, o con otro algoritmo
 *   exp / nbf        un token vencido (60 s de tolerancia de reloj)
 *   iss              un token de otro realm u otro servidor Keycloak
 *   aud = pevisa-api un token VÁLIDO del mismo realm, emitido para otra aplicación (otra-app)
 *   typ = Bearer     un ID token (typ "ID") o un refresh token (typ "Refresh") usado como token de acceso
 */
@Configuration
@EnableConfigurationProperties(KeycloakProperties.class)
public class JwtConfig {

    @Bean
    public JwtDecoder jwtDecoder(KeycloakProperties propiedades) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(propiedades.jwkSetUri())
                // Un solo algoritmo, el que usa el realm. Keycloak publica varios en su discovery
                // (PS384, ES384, EdDSA…); aceptar cualquiera amplía la superficie de ataque.
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .build();
        decoder.setJwtValidator(validadores(propiedades));
        return decoder;
    }

    /**
     * Las reglas, separadas del decodificador para que los tests las apliquen sobre tokens firmados
     * con una clave propia, sin levantar Keycloak.
     */
    public static OAuth2TokenValidator<Jwt> validadores(KeycloakProperties propiedades) {
        return new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(propiedades.issuerUri()),
                new JwtAudienceValidator(propiedades.audiencia()),
                new JwtClaimValidator<String>("typ", "Bearer"::equals));
    }
}
