package pe.com.pevisa.repuesto.seguridad;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class KeycloakRolesConverterTest {

    private final KeycloakRolesConverter convertidor = new KeycloakRolesConverter();

    private Jwt jwt(Map<String, Object> claims) {
        return new Jwt("t", Instant.now(), Instant.now().plusSeconds(60), Map.of("alg", "RS256"), claims);
    }

    private List<String> autoridades(Map<String, Object> claims) {
        return convertidor.convert(jwt(claims)).stream().map(GrantedAuthority::getAuthority).toList();
    }

    @Test
    @DisplayName("realm_access.roles se convierte en autoridades ROLE_*")
    void rolesDeRealm() {
        assertThat(autoridades(Map.of("sub", "x", "realm_access", Map.of("roles", List.of("ALMACEN", "VENTAS")))))
                .containsExactlyInAnyOrder("ROLE_ALMACEN", "ROLE_VENTAS");
    }

    @Test
    @DisplayName("Los roles técnicos que Keycloak agrega por defecto se descartan")
    void rolesTecnicosDescartados() {
        assertThat(autoridades(Map.of("sub", "x", "realm_access",
                Map.of("roles", List.of("default-roles-pevisa", "offline_access", "uma_authorization", "CONSULTA")))))
                .containsExactly("ROLE_CONSULTA");
    }

    @Test
    @DisplayName("Un rol con nombre parecido pero distinto (minúsculas) no concede nada")
    void nombreParecido() {
        assertThat(autoridades(Map.of("sub", "x", "realm_access", Map.of("roles", List.of("admin", "Admin"))))).isEmpty();
    }

    @Test
    @DisplayName("El claim 'roles' de primer nivel (formato de SB-08) se ignora: Keycloak no lo usa")
    void formatoAnteriorIgnorado() {
        assertThat(autoridades(Map.of("sub", "x", "roles", List.of("ADMIN")))).isEmpty();
    }

    @Test
    @DisplayName("Roles de cliente (resource_access) se ignoran: la API usa solo roles de realm")
    void rolesDeClienteIgnorados() {
        assertThat(autoridades(Map.of("sub", "x",
                "resource_access", Map.of("pevisa-api", Map.of("roles", List.of("ADMIN")))))).isEmpty();
    }

    @Test
    @DisplayName("Sin realm_access, o con un formato inesperado, no hay roles (y no hay excepción)")
    void formatosInesperados() {
        assertThat(autoridades(Map.of("sub", "x"))).isEmpty();
        assertThat(autoridades(Map.of("sub", "x", "realm_access", Map.of()))).isEmpty();
        assertThat(autoridades(Map.of("sub", "x", "realm_access", Map.of("roles", "ADMIN")))).isEmpty();
        assertThat(autoridades(Map.of("sub", "x", "realm_access", Map.of("roles", List.of(1, true))))).isEmpty();
    }
}
