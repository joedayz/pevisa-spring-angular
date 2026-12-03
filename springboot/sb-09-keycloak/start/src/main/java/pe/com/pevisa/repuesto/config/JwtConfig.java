package pe.com.pevisa.repuesto.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

/**
 * Emisión y validación de tokens con una clave simétrica (HS256).
 *
 * HS256 usa la MISMA clave para firmar y para verificar. Es simple y suficiente cuando
 * emisor y verificador son la misma aplicación, como aquí. Si otro servicio tuviera que
 * verificar tokens, tendría que conocer la clave, y quien la conoce también puede FIRMAR.
 * Para ese caso se usa un par de claves (RS256): el emisor firma con la privada y los demás
 * verifican con la pública. En SB-09, Keycloak hace exactamente eso.
 *
 * Esta clase es lo único que cambiará en SB-09: el JwtDecoder pasará a obtener la clave
 * pública de Keycloak, y el resto de la seguridad quedará igual.
 */
/**
 * TODO 4: Reemplazar HS256 por RS256 con las claves públicas de Keycloak.
 *   - Borrar el JwtEncoder y la clave secreta: la API ya no firma tokens.
 *   - JwtDecoder: NimbusJwtDecoder.withJwkSetUri(jwkSetUri).jwsAlgorithm(SignatureAlgorithm.RS256).build()
 *   - Un método estático validadores(KeycloakProperties) con un DelegatingOAuth2TokenValidator que combine:
 *       JwtValidators.createDefaultWithIssuer(issuerUri)
 *       new JwtAudienceValidator(audiencia)                  ← pregunta: ¿qué token de otra-app entra sin esto?
 *       new JwtClaimValidator<String>("typ", "Bearer"::equals) ← pregunta: ¿qué otros tokens emite Keycloak?
 *   - Cambiar @EnableConfigurationProperties a KeycloakProperties.
 *   Antes de escribir los validadores: pedir un token de pevisa-cli-dev y otro de otra-app y comparar aud, typ, azp.
 */
@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class JwtConfig {

    private SecretKey clave(JwtProperties propiedades) {
        return new SecretKeySpec(propiedades.secreto().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(JwtProperties propiedades) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(clave(propiedades)));
    }

    @Bean
    public JwtDecoder jwtDecoder(JwtProperties propiedades) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(clave(propiedades))
                // Algoritmo explícito. withSecretKey() ya usa HS256 por defecto, así que esta línea no
                // cambia el comportamiento: lo deja escrito. Lo importante es que el decodificador acepta
                // UN solo algoritmo, el que fija el servidor, y no el que declare la cabecera del token.
                // Por eso un token con "alg": "none" (sin firma) o firmado con otro algoritmo se rechaza
                // (AuthIntegracionTest#tokensMalos). Si se cambia a HS512, hay que cambiarlo también en JwtService.
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        // Validadores: firma (implícita), caducidad (exp, nbf, con 60 s de tolerancia de reloj)
        // y emisor (iss). Un token válido de otro sistema con la misma clave no pasa.
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(propiedades.emisor()));
        return decoder;
    }
}
