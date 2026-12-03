package pe.com.pevisa.repuesto.seguridad;

import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static pe.com.pevisa.repuesto.seguridad.TokensDePrueba.*;

/**
 * De punta a punta con la aplicación completa (H2): el token viaja en el encabezado, pasa por el
 * filtro real, las reglas de JwtConfig.validadores, KeycloakRolesConverter y @PreAuthorize.
 *
 * Lo único que se reemplaza es DE DÓNDE sale la clave pública (@TestBean): en producción, del JWKS de
 * Keycloak; aquí, de la clave generada por TokensDePrueba.
 * Solo se usan endpoints que no tocan Redis.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class KeycloakIntegracionTest {

    @Autowired MockMvc mockMvc;

    @TestBean
    JwtDecoder jwtDecoder;

    static JwtDecoder jwtDecoder() {
        return TokensDePrueba.decodificador();
    }

    private MockHttpServletRequestBuilder conToken(MockHttpServletRequestBuilder b, String token) {
        return b.header("Authorization", "Bearer " + token);
    }

    @Test
    @DisplayName("Token de acceso válido: entra, y /me muestra preferred_username (no el UUID de sub) y los roles")
    void tokenValido() throws Exception {
        String token = firmar(acceso("ana.almacen", "ALMACEN").build());

        mockMvc.perform(conToken(get("/api/v1/repuestos"), token)).andExpect(status().isOk());
        mockMvc.perform(conToken(get("/api/v1/auth/me"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("ana.almacen"))
                .andExpect(jsonPath("$.roles[0]").value("ALMACEN"));
    }

    @Test
    @DisplayName("Los roles de realm_access gobiernan el acceso real: CONSULTA lee, pero no ve pedidos")
    void rolesGobiernanElAcceso() throws Exception {
        String consulta = firmar(acceso("rosa.consulta", "CONSULTA").build());

        mockMvc.perform(conToken(get("/api/v1/repuestos"), consulta)).andExpect(status().isOk());
        mockMvc.perform(conToken(get("/api/v1/pedidos"), consulta))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("PROHIBIDO"));
    }

    @Test
    @DisplayName("Solo roles técnicos de Keycloak (default-roles, offline_access): autenticado pero sin permisos")
    void soloRolesTecnicos() throws Exception {
        String token = firmar(acceso("nuevo.usuario", "default-roles-pevisa", "offline_access").build());

        mockMvc.perform(conToken(get("/api/v1/auth/me"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles").isEmpty());
        mockMvc.perform(conToken(get("/api/v1/repuestos"), token)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Tokens que Keycloak emite pero NO son para esta API, y ataques: todos 401 con el mismo cuerpo")
    void tokensRechazados() throws Exception {
        Instant hace = Instant.now().minusSeconds(3600);
        JwtClaimsSet otraApp = JwtClaimsSet.from(acceso("admin.pevisa", "ADMIN").claim("azp", "otra-app").build())
                .claims(c -> c.remove("aud")).build();

        Map<String, String> casos = new LinkedHashMap<>();
        casos.put("otra aplicación del realm (sin aud) con ADMIN", firmar(otraApp));
        casos.put("ID token", firmar(acceso("admin.pevisa", "ADMIN").claim("typ", "ID").build()));
        casos.put("refresh token", firmar(acceso("admin.pevisa", "ADMIN").claim("typ", "Refresh").build()));
        casos.put("otro realm", firmar(acceso("admin.pevisa", "ADMIN").issuer("http://keycloak-de-prueba/realms/otro").build()));
        casos.put("vencido", firmar(acceso("admin.pevisa", "ADMIN").issuedAt(hace.minusSeconds(300)).expiresAt(hace).build()));
        casos.put("firmado con otra clave", firmarConOtraClave(acceso("admin.pevisa", "ADMIN").build()));
        casos.put("HS256 con la clave pública", firmarHs256ConClavePublica(acceso("admin.pevisa", "ADMIN").build()));

        SoftAssertions todos = new SoftAssertions();
        for (var caso : casos.entrySet()) {
            MvcResult r = mockMvc.perform(conToken(get("/api/v1/repuestos"), caso.getValue())).andReturn();
            todos.assertThat(r.getResponse().getStatus()).as(caso.getKey()).isEqualTo(401);
            todos.assertThat(r.getResponse().getContentAsString()).as(caso.getKey() + " (cuerpo)")
                    .contains("\"codigo\":\"NO_AUTENTICADO\"")
                    .doesNotContainIgnoringCase("audience").doesNotContainIgnoringCase("issuer")
                    .doesNotContainIgnoringCase("expired").doesNotContainIgnoringCase("signature");
        }
        todos.assertAll();
    }

    @Test
    @DisplayName("Sin token: 401 con WWW-Authenticate: Bearer")
    void sinToken() throws Exception {
        mockMvc.perform(get("/api/v1/repuestos"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", containsString("Bearer")))
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    }

    @Test
    @DisplayName("Actuator: health público y sin detalles; flyway exige ADMIN")
    void actuator() throws Exception {
        mockMvc.perform(get("/actuator/flyway")).andExpect(status().isUnauthorized());
        mockMvc.perform(conToken(get("/actuator/flyway"), firmar(acceso("ana", "ALMACEN").build()))).andExpect(status().isForbidden());
        mockMvc.perform(conToken(get("/actuator/flyway"), firmar(acceso("admin.pevisa", "ADMIN").build()))).andExpect(status().isOk());
    }

    @Test
    @DisplayName("V7 retiró las tablas de usuarios locales: Flyway la aplicó con éxito")
    void v7Aplicada() throws Exception {
        String cuerpo = mockMvc.perform(conToken(get("/actuator/flyway"), firmar(acceso("admin.pevisa", "ADMIN").build())))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        var migraciones = new tools.jackson.databind.ObjectMapper().readTree(cuerpo)
                .path("contexts").path("pevisa-repuestos").path("flywayBeans").path("flyway").path("migrations");
        var v7 = java.util.stream.StreamSupport.stream(migraciones.spliterator(), false)
                .filter(m -> "7".equals(m.path("version").asText()))
                .findFirst().orElseThrow(() -> new AssertionError("no está la migración 7"));

        org.assertj.core.api.Assertions.assertThat(v7.path("state").asText()).isEqualTo("SUCCESS");
        org.assertj.core.api.Assertions.assertThat(v7.path("description").asText()).isEqualTo("retirar usuarios locales");
    }
}
