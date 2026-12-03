package pe.com.pevisa.repuesto.seguridad;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pe.com.pevisa.repuesto.seguridad.TokensDePrueba.*;

/**
 * Las reglas de validación de JwtConfig, una por una, sin Spring ni Keycloak.
 * Cada caso rechazado reproduce un token que Keycloak REALMENTE emite (otra aplicación, ID token,
 * refresh token) o un ataque conocido.
 */
class ValidacionTokenKeycloakTest {

    private final JwtDecoder decoder = decodificador();

    private void rechazado(String token) {
        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("Control: un token de acceso con la forma de Keycloak es aceptado")
    void tokenValido() {
        Jwt jwt = decoder.decode(firmar(acceso("ana.almacen", "ALMACEN").build()));

        assertThat(jwt.getClaimAsString("preferred_username")).isEqualTo("ana.almacen");
        assertThat(jwt.getAudience()).containsExactly(AUDIENCIA);
    }

    @Test
    @DisplayName("aud como texto (lo que Keycloak emite con un solo audience mapper) también es aceptado")
    void audienciaComoTexto() {
        assertThat(decoder.decode(firmar(acceso("ana", "ALMACEN").claim("aud", AUDIENCIA).build()))).isNotNull();
    }

    @Test
    @DisplayName("aud con varias audiencias, entre ellas pevisa-api: aceptado")
    void variasAudiencias() {
        assertThat(decoder.decode(firmar(acceso("ana", "ALMACEN").audience(List.of("account", AUDIENCIA)).build()))).isNotNull();
    }

    @Test
    @DisplayName("Token de OTRA aplicación del mismo realm (sin aud): rechazado aunque traiga ADMIN")
    void otraAplicacionDelRealm() {
        JwtClaimsSet otraApp = acceso("admin.pevisa", "ADMIN").claim("azp", "otra-app").build();
        // Así lo emitió Keycloak para otra-app: mismo iss, misma firma, rol ADMIN... y sin "aud".
        JwtClaimsSet sinAud = JwtClaimsSet.from(otraApp).claims(c -> c.remove("aud")).build();

        rechazado(firmar(sinAud));
    }

    @Test
    @DisplayName("aud de otro destinatario: rechazado")
    void audienciaAjena() {
        rechazado(firmar(acceso("ana", "ALMACEN").audience(List.of("account")).build()));
    }

    @Test
    @DisplayName("ID token (typ ID) usado como token de acceso: rechazado")
    void idToken() {
        rechazado(firmar(acceso("ana", "ALMACEN").claim("typ", "ID").build()));
    }

    @Test
    @DisplayName("Refresh token (typ Refresh) usado como token de acceso: rechazado")
    void refreshToken() {
        rechazado(firmar(acceso("ana", "ALMACEN").claim("typ", "Refresh").build()));
    }

    @Test
    @DisplayName("Sin claim typ: rechazado (no se puede saber qué clase de token es)")
    void sinTyp() {
        JwtClaimsSet c = acceso("ana", "ALMACEN").build();
        rechazado(firmar(JwtClaimsSet.from(c).claims(m -> m.remove("typ")).build()));
    }

    @Test
    @DisplayName("Otro realm u otro servidor (iss distinto): rechazado")
    void otroEmisor() {
        rechazado(firmar(acceso("ana", "ALMACEN").issuer("http://keycloak-de-prueba/realms/otro-realm").build()));
    }

    @Test
    @DisplayName("Vencido: rechazado")
    void vencido() {
        Instant hace = Instant.now().minusSeconds(3600);
        rechazado(firmar(acceso("ana", "ALMACEN").issuedAt(hace.minusSeconds(300)).expiresAt(hace).build()));
    }

    @Test
    @DisplayName("Firmado con una clave que no es la del realm: rechazado")
    void otraClave() {
        rechazado(firmarConOtraClave(acceso("ana", "ADMIN").build()));
    }

    @Test
    @DisplayName("Confusión de algoritmo: HS256 usando la clave pública como secreto: rechazado")
    void confusionDeAlgoritmo() {
        rechazado(firmarHs256ConClavePublica(acceso("ana", "ADMIN").build()));
    }
}
