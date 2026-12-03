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
import pe.com.pevisa.repuesto.controller.UsuarioController;
import pe.com.pevisa.repuesto.service.AuthService;
import pe.com.pevisa.repuesto.service.PedidoService;
import pe.com.pevisa.repuesto.service.RepuestoService;
import pe.com.pevisa.repuesto.service.UsuarioService;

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
@WebMvcTest(controllers = {RepuestoController.class, PedidoController.class, UsuarioController.class, AuthController.class})
@Import(SeguridadConfig.class)
class SeguridadAutorizacionTest {

    @Autowired MockMvc mockMvc;

    @MockitoBean JwtDecoder jwtDecoder;
    @MockitoBean RepuestoService repuestoService;
    @MockitoBean PedidoService pedidoService;
    @MockitoBean UsuarioService usuarioService;
    @MockitoBean AuthService authService;

    private static final Set<String> TODOS = Set.of("ADMIN", "ALMACEN", "VENTAS", "CONSULTA");
    private static final Set<String> ESCRIBEN_CATALOGO = Set.of("ADMIN", "ALMACEN");
    private static final Set<String> VEN_PEDIDOS = Set.of("ADMIN", "VENTAS");
    private static final Set<String> SOLO_ADMIN = Set.of("ADMIN");

    private static final String REPUESTO_JSON = """
            {"codigo":"EMP-001","descripcion":"Empaquetadura","division":"BOSCH",
             "marca":"Bosch","precio":50.00,"stock":10}""";
    private static final String USUARIO_JSON = """
            {"username":"nuevo.usuario","password":"una-clave-larga-123","nombre":"Nuevo","roles":["CONSULTA"]}""";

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
            // Pedidos del ERP: ventas y administración
            new Endpoint(HttpMethod.GET, "/api/v1/pedidos", null, VEN_PEDIDOS, 200),
            new Endpoint(HttpMethod.GET, "/api/v1/pedidos/PED-1", null, VEN_PEDIDOS, 200),
            new Endpoint(HttpMethod.GET, "/api/v1/pedidos/repuesto/EMP-001", null, VEN_PEDIDOS, 200),
            new Endpoint(HttpMethod.GET, "/api/v1/pedidos/repuesto/EMP-001/resumen", null, VEN_PEDIDOS, 200),
            // Usuarios: solo administración
            new Endpoint(HttpMethod.POST, "/api/v1/usuarios", USUARIO_JSON, SOLO_ADMIN, 201),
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
    @DisplayName("El login es el único endpoint que se alcanza sin token")
    void loginEsPublico() throws Exception {
        mockMvc.perform(request(HttpMethod.POST, "/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ana\",\"password\":\"x\"}"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Un endpoint que no existe, sin token, responde 401 y no 404: no revela qué rutas hay")
    void rutaInexistenteSinTokenEs401() throws Exception {
        mockMvc.perform(request(HttpMethod.GET, "/api/v1/ruta-secreta"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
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

    // ══════════════════════════════════════════════════════════════════════
    // Del token a los permisos
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Spring Security 7 agrega además una autoridad FACTOR_BEARER: registra QUÉ factor autenticó al
     * usuario (base de la autenticación multifactor). No es un rol ni concede permisos, por eso
     * estas pruebas miran solo las autoridades ROLE_*.
     */
    private static List<String> roles(Collection<? extends GrantedAuthority> autoridades) {
        return autoridades.stream().map(GrantedAuthority::getAuthority).filter(a -> a.startsWith("ROLE_")).toList();
    }

    @Test
    @DisplayName("El claim 'roles' del token se convierte en autoridades ROLE_*")
    void claimRolesAAutoridades() {
        Jwt jwt = new Jwt("t", Instant.now(), Instant.now().plusSeconds(60),
                java.util.Map.of("alg", "HS256"), java.util.Map.of("sub", "ana", "roles", List.of("ALMACEN", "VENTAS")));

        Collection<GrantedAuthority> autoridades = new SeguridadConfig().jwtAuthenticationConverter().convert(jwt).getAuthorities();

        assertThat(roles(autoridades)).containsExactlyInAnyOrder("ROLE_ALMACEN", "ROLE_VENTAS");
    }

    @Test
    @DisplayName("Un token sin claim 'roles' no concede ningún permiso")
    void sinRolesNoConcedeNada() {
        Jwt jwt = new Jwt("t", Instant.now(), Instant.now().plusSeconds(60),
                java.util.Map.of("alg", "HS256"), java.util.Map.of("sub", "ana"));

        assertThat(roles(new SeguridadConfig().jwtAuthenticationConverter().convert(jwt).getAuthorities())).isEmpty();
    }

    @Test
    @DisplayName("/auth/me devuelve usuario y roles tomados del token")
    void me() throws Exception {
        mockMvc.perform(request(HttpMethod.GET, "/api/v1/auth/me")
                        .with(jwt().jwt(j -> j.subject("ana.almacen").claim("roles", List.of("ALMACEN")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("ana.almacen"))
                .andExpect(jsonPath("$.roles[0]").value("ALMACEN"));
    }

    @Test
    @DisplayName("Un token sin claim 'roles' no rompe /auth/me: devuelve lista vacía")
    void meSinRoles() throws Exception {
        mockMvc.perform(request(HttpMethod.GET, "/api/v1/auth/me").with(jwt().jwt(j -> j.subject("sin.roles"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles").isEmpty());
    }
}
