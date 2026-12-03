package pe.com.pevisa.repuesto.seguridad;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import pe.com.pevisa.repuesto.config.SeguridadConfig;
import pe.com.pevisa.repuesto.controller.AuthController;
import pe.com.pevisa.repuesto.controller.PedidoController;
import pe.com.pevisa.repuesto.controller.RepuestoController;
import pe.com.pevisa.repuesto.service.PedidoService;
import pe.com.pevisa.repuesto.service.RepuestoService;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * LA MATRIZ DE PERMISOS: cada rol contra cada endpoint.
 *
 * Una tabla de permisos que nadie ejecuta se desactualiza en silencio: alguien agrega un
 * endpoint, olvida la anotación y queda abierto para cualquier usuario autenticado. Este test
 * recorre todos los endpoints con los cuatro roles y con ningún token, y exige el resultado exacto.
 *
 * Los servicios son mocks: aquí solo se prueba QUIÉN puede entrar, no qué hace al entrar.
 * Se importa SeguridadConfig real, así que las reglas probadas son las de producción.
 */
@WebMvcTest(controllers = {RepuestoController.class, PedidoController.class, AuthController.class})
@Import(SeguridadConfig.class)
class SeguridadAutorizacionTest {

    @Autowired MockMvc mockMvc;

    @MockitoBean JwtDecoder jwtDecoder;
    @MockitoBean RepuestoService repuestoService;
    @MockitoBean pe.com.pevisa.repuesto.service.HistorialService historialService;   // SB-10
    @MockitoBean PedidoService pedidoService;

    private static final Set<String> TODOS = Set.of("ADMIN", "ALMACEN", "VENTAS", "CONSULTA");
    private static final Set<String> ESCRIBEN_CATALOGO = Set.of("ADMIN", "ALMACEN");
    private static final Set<String> VEN_PEDIDOS = Set.of("ADMIN", "VENTAS");

    private static final String REPUESTO_JSON = """
            {"codigo":"EMP-001","descripcion":"Empaquetadura","division":"BOSCH",
             "marca":"Bosch","precio":50.00,"stock":10}""";

    /** metodo, ruta, cuerpo, roles permitidos, status esperado cuando se permite */
    private record Endpoint(HttpMethod metodo, String ruta, String cuerpo, Set<String> permitidos, int statusOk) {
        @Override public String toString() { return metodo + " " + ruta; }
    }

    private static final List<Endpoint> ENDPOINTS = List.of(
            // Catálogo: lectura para todos
            new Endpoint(HttpMethod.GET, "/api/v1/repuestos", null, TODOS, 200),
            new Endpoint(HttpMethod.GET, "/api/v1/repuestos/1", null, TODOS, 200),
            new Endpoint(HttpMethod.GET, "/api/v1/repuestos/paginado", null, TODOS, 200),
            new Endpoint(HttpMethod.GET, "/api/v1/repuestos/stock-bajo", null, TODOS, 200),
            new Endpoint(HttpMethod.GET, "/api/v1/repuestos/buscar?q=toyota", null, TODOS, 200),
            // Catálogo: escritura solo almacén y administración
            new Endpoint(HttpMethod.POST, "/api/v1/repuestos", REPUESTO_JSON, ESCRIBEN_CATALOGO, 201),
            new Endpoint(HttpMethod.PUT, "/api/v1/repuestos/1", REPUESTO_JSON, ESCRIBEN_CATALOGO, 200),
            new Endpoint(HttpMethod.DELETE, "/api/v1/repuestos/1", null, ESCRIBEN_CATALOGO, 204),
            // Historial (SB-10): solo administración
            new Endpoint(HttpMethod.GET, "/api/v1/repuestos/1/historial", null, Set.of("ADMIN"), 200),
            // Pedidos del ERP: ventas y administración
            new Endpoint(HttpMethod.GET, "/api/v1/pedidos", null, VEN_PEDIDOS, 200),
            new Endpoint(HttpMethod.GET, "/api/v1/pedidos/PED-1", null, VEN_PEDIDOS, 200),
            new Endpoint(HttpMethod.GET, "/api/v1/pedidos/repuesto/EMP-001", null, VEN_PEDIDOS, 200),
            new Endpoint(HttpMethod.GET, "/api/v1/pedidos/repuesto/EMP-001/resumen", null, VEN_PEDIDOS, 200),
            // Perfil: cualquier autenticado
            new Endpoint(HttpMethod.GET, "/api/v1/auth/me", null, TODOS, 200)
    );

    private MockHttpServletRequestBuilder peticion(Endpoint e) {
        MockHttpServletRequestBuilder b = request(e.metodo(), e.ruta());
        if (e.cuerpo() != null) b.contentType(MediaType.APPLICATION_JSON).content(e.cuerpo());
        return b;
    }

    // ══════════════════════════════════════════════════════════════════════
    // La matriz
    // ══════════════════════════════════════════════════════════════════════

    static Stream<org.junit.jupiter.params.provider.Arguments> rolPorEndpoint() {
        return ENDPOINTS.stream().flatMap(e ->
                TODOS.stream().sorted().map(rol -> arguments(e, rol)));
    }

    @ParameterizedTest(name = "{0} con rol {1}")
    @MethodSource("rolPorEndpoint")
    @DisplayName("Cada rol puede o no puede, según la matriz")
    void matrizDePermisos(Endpoint e, String rol) throws Exception {
        var resultado = mockMvc.perform(peticion(e)
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_" + rol))));

        if (e.permitidos().contains(rol)) {
            resultado.andExpect(status().is(e.statusOk()));
        } else {
            resultado
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.codigo").value("PROHIBIDO"));
        }
    }

    static Stream<Endpoint> todosLosEndpoints() {
        return ENDPOINTS.stream();
    }

    @ParameterizedTest(name = "{0} sin token")
    @MethodSource("todosLosEndpoints")
    @DisplayName("Sin token todo endpoint protegido responde 401 NO_AUTENTICADO")
    void sinTokenEs401(Endpoint e) throws Exception {
        mockMvc.perform(peticion(e))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(header().string("WWW-Authenticate", containsString("Bearer")))
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    }

    @Test
    @DisplayName("SB-09: ya no existe POST /auth/login; la API no recibe contraseñas")
    void noHayLoginLocal() throws Exception {
        mockMvc.perform(request(HttpMethod.POST, "/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ana\",\"password\":\"x\"}"))
                .andExpect(status().isUnauthorized());   // ruta inexistente y sin token: 401, no 404
    }

    @Test
    @DisplayName("Un endpoint que no existe, sin token, responde 401 y no 404: no revela qué rutas hay")
    void rutaInexistenteSinTokenEs401() throws Exception {
        mockMvc.perform(request(HttpMethod.GET, "/api/v1/ruta-secreta"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    }

    /**
     * Encontrado en la prueba real: con Keycloak caído y sin claves en caché, un token VÁLIDO recibía
     * 401 "Inicie sesión nuevamente". Volver a iniciar sesión no arregla nada: el problema es del servidor.
     * El decodificador lanza JwtException (no BadJwtException), que Spring convierte en
     * AuthenticationServiceException, y que por defecto se relanzaba en vez de llegar a nuestro manejador.
     */
    @Test
    @DisplayName("Keycloak no responde al buscar las claves: 503 IDENTIDAD_NO_DISPONIBLE, no 401")
    void servidorDeIdentidadCaido() throws Exception {
        org.mockito.Mockito.when(jwtDecoder.decode("token.valido.pero.sin.claves"))
                .thenThrow(new org.springframework.security.oauth2.jwt.JwtException(
                        "An error occurred while attempting to decode the Jwt: I/O error on GET request for \"http://keycloak:8080/certs\""));

        mockMvc.perform(request(HttpMethod.GET, "/api/v1/repuestos").header("Authorization", "Bearer token.valido.pero.sin.claves"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.codigo").value("IDENTIDAD_NO_DISPONIBLE"))
                .andExpect(jsonPath("$.instance").value("/api/v1/repuestos"))
                .andExpect(jsonPath("$.detail", org.hamcrest.Matchers.not(containsString("keycloak:8080"))));
    }

    @Test
    @DisplayName("Un token inválido (el decodificador lo rechaza) responde 401 con el mismo cuerpo que sin token")
    void tokenInvalidoEs401() throws Exception {
        org.mockito.Mockito.when(jwtDecoder.decode("basura"))
                .thenThrow(new org.springframework.security.oauth2.jwt.BadJwtException("firma inválida"));

        mockMvc.perform(request(HttpMethod.GET, "/api/v1/repuestos").header("Authorization", "Bearer basura"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"))
                // No se filtra el motivo de la validación
                .andExpect(jsonPath("$.detail", org.hamcrest.Matchers.not(containsString("firma"))));
    }

    // La conversión de realm_access.roles y el nombre de usuario (preferred_username) se prueban en
    // KeycloakRolesConverterTest y KeycloakIntegracionTest. Aquí no: el atajo jwt() de spring-security-test
    // recibe las autoridades ya hechas y NO pasa por nuestro convertidor, así que no probaría nada.
}
