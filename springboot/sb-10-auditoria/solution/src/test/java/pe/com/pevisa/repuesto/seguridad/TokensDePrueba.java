package pe.com.pevisa.repuesto.seguridad;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import pe.com.pevisa.repuesto.config.JwtConfig;
import pe.com.pevisa.repuesto.config.KeycloakProperties;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Hace de Keycloak en los tests: genera un par de claves RSA y firma tokens con la MISMA forma que los
 * que emite Keycloak 26.8.2 (observados en un token real; ver la guía): iss, aud, azp, typ "Bearer",
 * preferred_username y realm_access.roles.
 *
 * El decodificador usa la clave pública generada, pero las reglas de validación son las de producción
 * (JwtConfig.validadores). Así se prueba lo que de verdad decide si un token entra, sin levantar Keycloak.
 */
public final class TokensDePrueba {

    public static final String ISSUER = "http://keycloak-de-prueba/realms/pevisa";
    public static final String AUDIENCIA = "pevisa-api";
    public static final KeycloakProperties PROPIEDADES = new KeycloakProperties(
            ISSUER, ISSUER + "/protocol/openid-connect/certs", AUDIENCIA);

    private static final KeyPair CLAVES = generar();
    private static final KeyPair OTRAS_CLAVES = generar();

    private TokensDePrueba() {
    }

    private static KeyPair generar() {
        try {
            KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
            g.initialize(2048);
            return g.generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** El decodificador de producción, pero con la clave pública de prueba. */
    public static JwtDecoder decodificador() {
        NimbusJwtDecoder d = NimbusJwtDecoder.withPublicKey((RSAPublicKey) CLAVES.getPublic())
                .signatureAlgorithm(SignatureAlgorithm.RS256).build();
        d.setJwtValidator(JwtConfig.validadores(PROPIEDADES));
        return d;
    }

    /** Claims de un token de acceso válido, como los de Keycloak. Se modifican para cada ataque. */
    public static JwtClaimsSet.Builder acceso(String usuario, String... roles) {
        Instant ahora = Instant.now();
        return JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(UUID.randomUUID().toString())          // en Keycloak, "sub" es un UUID
                .audience(List.of(AUDIENCIA))
                .issuedAt(ahora)
                .expiresAt(ahora.plusSeconds(300))
                .id(UUID.randomUUID().toString())
                .claim("typ", "Bearer")
                .claim("azp", "pevisa-angular")
                .claim("preferred_username", usuario)
                .claim("realm_access", Map.of("roles", List.of(roles)));
    }

    public static String firmar(JwtClaimsSet claims) {
        return firmarCon(CLAVES, claims);
    }

    /** Firmado con una clave que la API no conoce. */
    public static String firmarConOtraClave(JwtClaimsSet claims) {
        return firmarCon(OTRAS_CLAVES, claims);
    }

    /** HS256 usando la clave PÚBLICA como secreto: el clásico ataque de confusión de algoritmo. */
    public static String firmarHs256ConClavePublica(JwtClaimsSet claims) {
        byte[] publica = CLAVES.getPublic().getEncoded();
        var secreto = new javax.crypto.spec.SecretKeySpec(publica, "HmacSHA256");
        var enc = new NimbusJwtEncoder(new com.nimbusds.jose.jwk.source.ImmutableSecret<>(secreto));
        return enc.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    private static String firmarCon(KeyPair par, JwtClaimsSet claims) {
        RSAKey jwk = new RSAKey.Builder((RSAPublicKey) par.getPublic())
                .privateKey((RSAPrivateKey) par.getPrivate()).keyID("clave-de-prueba").build();
        var enc = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(jwk)));
        return enc.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims)).getTokenValue();
    }
}
